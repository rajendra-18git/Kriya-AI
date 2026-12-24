package ai.taskpilot.ai.service;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import ai.taskpilot.ai.dto.ExtractedTaskDto;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.entity.AiUsage;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TimeWindow;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extracts structured, preview-only tasks from English, Telugu, Romanized Telugu,
 * and mixed-language inputs using Sarvam AI (sarvam-105b).
 * Never persists extracted tasks automatically.
 */
@Service
public class TaskExtractionServiceImpl implements TaskExtractionService {

    private static final Logger log = LoggerFactory.getLogger(TaskExtractionServiceImpl.class);
    private static final BigDecimal ONE_MILLION = BigDecimal.valueOf(1_000_000L);
    private static final int MAX_EXTRACTED_TASKS = 15;
    private static final int MAX_SUBTASKS_PER_TASK = 10;

    private final SarvamAiClient sarvamAiClient;
    private final AiUsageRepository aiUsageRepository;
    private final UserRepository userRepository;
    private final AiRateLimiter rateLimiter;
    private final SarvamProperties sarvamProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String defaultTimezone;

    public TaskExtractionServiceImpl(
            SarvamAiClient sarvamAiClient,
            AiUsageRepository aiUsageRepository,
            UserRepository userRepository,
            AiRateLimiter rateLimiter,
            SarvamProperties sarvamProperties,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.sarvamAiClient = sarvamAiClient;
        this.aiUsageRepository = aiUsageRepository;
        this.userRepository = userRepository;
        this.rateLimiter = rateLimiter;
        this.sarvamProperties = sarvamProperties;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional
    public ExtractTasksResponse extractTasks(UUID userId, String userTimezone, ExtractTasksRequest request) {
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw ApiException.badRequest("Input text is required");
        }

        rateLimiter.checkAndAcquire(userId);
        enforceDailyLimit(userId);

        ZoneId zoneId = TimezoneUtils.parseOrDefault(userTimezone, defaultTimezone);
        LocalDate referenceDate = request.referenceDate() != null
                ? request.referenceDate()
                : Instant.now(clock).atZone(zoneId).toLocalDate();

        String systemPrompt = buildSystemPrompt(referenceDate, zoneId.getId());
        String userPrompt = request.text().trim();

        SarvamChatResult result = sarvamAiClient.chatJsonCompletion(systemPrompt, userPrompt, buildJsonSchema());

        recordUsage(userId, result);
        return parseAndValidateResponse(result.content());
    }

    private void enforceDailyLimit(UUID userId) {
        int limit = sarvamProperties.dailyRequestLimit();
        if (limit <= 0) {
            return;
        }
        Instant twentyFourHoursAgo = Instant.now(clock).minusSeconds(86_400);
        long used = aiUsageRepository.countByUserIdAndCreatedAtAfter(userId, twentyFourHoursAgo);
        if (used >= limit) {
            throw ApiException.tooManyRequests(
                    "Daily AI usage limit (" + limit + " requests) reached. Please add tasks manually."
            );
        }
    }

    private void recordUsage(UUID userId, SarvamChatResult result) {
        User user = userRepository.getReferenceById(userId);
        AiUsage usage = new AiUsage();
        usage.setUser(user);
        usage.setOperation(AiOperation.LLM_EXTRACT);
        usage.setModel(result.model());
        usage.setInputTokens(Math.max(0, result.inputTokens()));
        usage.setOutputTokens(Math.max(0, result.outputTokens()));
        usage.setAudioDurationSeconds(BigDecimal.ZERO);
        usage.setEstimatedCost(estimateCostInr(usage.getInputTokens(), usage.getOutputTokens()));
        usage.setCreatedAt(Instant.now(clock));
        aiUsageRepository.save(usage);
    }

    private BigDecimal estimateCostInr(int inputTokens, int outputTokens) {
        BigDecimal inCost = sarvamProperties.inputCostPerMillionInr()
                .multiply(BigDecimal.valueOf(inputTokens))
                .divide(ONE_MILLION, 6, RoundingMode.HALF_UP);
        BigDecimal outCost = sarvamProperties.outputCostPerMillionInr()
                .multiply(BigDecimal.valueOf(outputTokens))
                .divide(ONE_MILLION, 6, RoundingMode.HALF_UP);
        return inCost.add(outCost);
    }

    ExtractTasksResponse parseAndValidateResponse(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw ApiException.unprocessable("AI returned an empty response");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawJson.trim());
        } catch (Exception ex) {
            log.warn("Failed to parse AI JSON output");
            throw ApiException.unprocessable("AI returned invalid JSON that could not be parsed");
        }

        JsonNode tasksNode = root.path("tasks");
        if (!root.isObject() || !tasksNode.isArray()) {
            throw ApiException.unprocessable("AI response must contain a 'tasks' JSON array");
        }

        if (tasksNode.size() > MAX_EXTRACTED_TASKS) {
            throw ApiException.unprocessable("AI returned too many tasks (" + tasksNode.size() + ")");
        }

        List<ExtractedTaskDto> tasks = new ArrayList<>();
        for (JsonNode node : tasksNode) {
            tasks.add(validateTaskNode(node));
        }

        List<String> clarifications = new ArrayList<>();
        JsonNode clarNode = root.path("clarifications");
        if (clarNode.isArray()) {
            for (JsonNode c : clarNode) {
                if (c.isTextual() && !c.asText().isBlank()) {
                    clarifications.add(truncate(c.asText().trim(), 300));
                }
            }
        }

        return new ExtractTasksResponse(tasks, clarifications);
    }

    private ExtractedTaskDto validateTaskNode(JsonNode node) {
        if (!node.isObject()) {
            throw ApiException.unprocessable("Each extracted task must be a JSON object");
        }

        String title = node.path("title").asText(null);
        if (title == null || title.isBlank()) {
            throw ApiException.unprocessable("Extracted task is missing a valid title");
        }
        title = truncate(title.trim(), 200);

        String description = node.hasNonNull("description") && node.get("description").isTextual()
                ? truncate(node.get("description").asText().trim(), 1000)
                : null;
        if (description != null && description.isBlank()) {
            description = null;
        }

        Instant deadline = parseOptionalInstant(node.path("deadline"));
        LocalDate preferredDate = parseOptionalLocalDate(node.path("preferredDate"));
        TimeWindow timeWindow = parseTimeWindow(node.path("preferredTimeWindow").asText("ANY"));
        TaskPriority priority = parsePriority(node.path("priority").asText("MEDIUM"));

        int duration = node.path("estimatedDurationMinutes").asInt(30);
        if (duration < 5 || duration > 480) {
            duration = Math.max(5, Math.min(480, duration));
        }
        boolean durationEstimated = !node.has("durationEstimated") || node.path("durationEstimated").asBoolean(true);

        List<String> subtasks = new ArrayList<>();
        JsonNode subNode = node.path("subtasks");
        if (subNode.isArray()) {
            for (JsonNode s : subNode) {
                if (s.isTextual() && !s.asText().isBlank() && subtasks.size() < MAX_SUBTASKS_PER_TASK) {
                    subtasks.add(truncate(s.asText().trim(), 200));
                }
            }
        }

        return new ExtractedTaskDto(
                title,
                description,
                deadline,
                preferredDate,
                timeWindow,
                priority,
                duration,
                durationEstimated,
                subtasks
        );
    }

    private Instant parseOptionalInstant(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty() || text.equalsIgnoreCase("null")) {
            return null;
        }
        try {
            return Instant.parse(text);
        } catch (DateTimeParseException ex1) {
            try {
                return OffsetDateTime.parse(text).toInstant();
            } catch (DateTimeParseException ex2) {
                throw ApiException.unprocessable("Invalid deadline timestamp returned by AI: " + text);
            }
        }
    }

    private LocalDate parseOptionalLocalDate(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText("").trim();
        if (text.isEmpty() || text.equalsIgnoreCase("null")) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ex) {
            throw ApiException.unprocessable("Invalid preferredDate returned by AI: " + text);
        }
    }

    private TimeWindow parseTimeWindow(String raw) {
        if (raw == null || raw.isBlank()) {
            return TimeWindow.ANY;
        }
        try {
            return TimeWindow.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return TimeWindow.ANY;
        }
    }

    private TaskPriority parsePriority(String raw) {
        if (raw == null || raw.isBlank()) {
            return TaskPriority.MEDIUM;
        }
        try {
            return TaskPriority.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return TaskPriority.MEDIUM;
        }
    }

    private String truncate(String value, int maxLen) {
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    private String buildSystemPrompt(LocalDate referenceDate, String timezone) {
        return """
                You are TaskPilot AI, a task extraction engine for English, Telugu, Romanized Telugu (Tenglish), and mixed-language inputs.
                Current local date: %s (timezone: %s).
                Common Telugu/Tenglish cues:
                - "eeroju" / "today" = %s
                - "repu" / "tomorrow" = %s
                - "ellundi" / "day after tomorrow" = %s
                - "morning" / "udayam" = MORNING
                - "afternoon" / "madhyahnam" = AFTERNOON
                - "evening" / "sayantram" = EVENING

                Rules:
                1. Extract all actionable tasks from the user's message.
                2. Output concise, clear English titles and descriptions even if the input is Telugu or Tenglish.
                3. Resolve relative dates strictly against Current local date (%s).
                4. NEVER invent explicit deadlines. Set "deadline" to null unless an exact due date/time is clearly stated.
                5. Treat estimatedDurationMinutes (5-480), priority (LOW|MEDIUM|HIGH|URGENT), and subtasks as helpful editable suggestions; set durationEstimated=true unless the user gave an explicit duration.
                6. Do NOT invent project requirements not implied by the user input.
                7. If any date, time, or task intent is ambiguous, add a brief question to "clarifications".
                8. Return ONLY valid JSON matching the schema.
                """.formatted(
                referenceDate, timezone,
                referenceDate,
                referenceDate.plusDays(1),
                referenceDate.plusDays(2),
                referenceDate
        );
    }

    private Map<String, Object> buildJsonSchema() {
        Map<String, Object> taskProps = new LinkedHashMap<>();
        taskProps.put("title", Map.of("type", "string"));
        taskProps.put("description", Map.of("type", List.of("string", "null")));
        taskProps.put("deadline", Map.of("type", List.of("string", "null")));
        taskProps.put("preferredDate", Map.of("type", List.of("string", "null")));
        taskProps.put("preferredTimeWindow", Map.of("type", "string", "enum", List.of("MORNING", "AFTERNOON", "EVENING", "ANY")));
        taskProps.put("priority", Map.of("type", "string", "enum", List.of("LOW", "MEDIUM", "HIGH", "URGENT")));
        taskProps.put("estimatedDurationMinutes", Map.of("type", "integer"));
        taskProps.put("durationEstimated", Map.of("type", "boolean"));
        taskProps.put("subtasks", Map.of("type", "array", "items", Map.of("type", "string")));

        Map<String, Object> taskItem = Map.of(
                "type", "object",
                "properties", taskProps,
                "required", List.of(
                        "title", "description", "deadline", "preferredDate",
                        "preferredTimeWindow", "priority", "estimatedDurationMinutes",
                        "durationEstimated", "subtasks"
                ),
                "additionalProperties", false
        );

        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "tasks", Map.of("type", "array", "items", taskItem),
                        "clarifications", Map.of("type", "array", "items", Map.of("type", "string"))
                ),
                "required", List.of("tasks", "clarifications"),
                "additionalProperties", false
        );

        return Map.of(
                "name", "task_extraction_result",
                "strict", true,
                "schema", schema
        );
    }
}
