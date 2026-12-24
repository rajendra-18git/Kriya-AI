package ai.taskpilot.briefing.service;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamTtsResult;
import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.entity.AiUsage;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.briefing.dto.BriefingRequest;
import ai.taskpilot.briefing.dto.BriefingResponse;
import ai.taskpilot.briefing.entity.BriefingCache;
import ai.taskpilot.briefing.repository.BriefingCacheRepository;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.exception.SarvamException;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds daily briefings locally in English or Telugu (zero LLM cost).
 * Calls Sarvam bulbul:v4-flash TTS only on user request and caches audio on disk
 * keyed by (userId, date, language, model, contentHash).
 */
@Service
public class BriefingServiceImpl implements BriefingService {

    private static final Logger log = LoggerFactory.getLogger(BriefingServiceImpl.class);

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ScheduleBlockRepository blockRepository;
    private final BriefingCacheRepository cacheRepository;
    private final AiUsageRepository aiUsageRepository;
    private final SarvamAiClient sarvamAiClient;
    private final SarvamProperties properties;
    private final Clock clock;
    private final String defaultTimezone;

    public BriefingServiceImpl(
            UserRepository userRepository,
            TaskRepository taskRepository,
            ScheduleBlockRepository blockRepository,
            BriefingCacheRepository cacheRepository,
            AiUsageRepository aiUsageRepository,
            SarvamAiClient sarvamAiClient,
            SarvamProperties properties,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.blockRepository = blockRepository;
        this.cacheRepository = cacheRepository;
        this.aiUsageRepository = aiUsageRepository;
        this.sarvamAiClient = sarvamAiClient;
        this.properties = properties;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional(readOnly = true)
    public BriefingResponse getWrittenBriefing(UUID userId, BriefingRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request != null && request.date() != null
                ? request.date()
                : Instant.now(clock).atZone(zoneId).toLocalDate();
        String lang = resolveLanguage(request, user);
        String script = buildScript(user, date, zoneId, lang);
        return new BriefingResponse(date.toString(), lang, script, null, null, false, false, properties.ttsModel(), null);
    }

    @Override
    @Transactional
    public BriefingResponse getAudioBriefing(UUID userId, BriefingRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request != null && request.date() != null
                ? request.date()
                : Instant.now(clock).atZone(zoneId).toLocalDate();
        String lang = resolveLanguage(request, user);
        String model = properties.ttsModel();
        String script = buildScript(user, date, zoneId, lang);
        String contentHash = sha256(userId + "|" + date + "|" + lang + "|" + model + "|" + script);

        // 1. Check cache first (avoid repeated TTS charges!)
        Optional<BriefingCache> cachedOpt = cacheRepository
                .findByUserIdAndBriefingDateAndLanguageAndModelAndContentHash(userId, date, lang, model, contentHash);
        if (cachedOpt.isPresent()) {
            Path path = Path.of(cachedOpt.get().getFilePath());
            if (Files.exists(path)) {
                try {
                    byte[] bytes = Files.readAllBytes(path);
                    return new BriefingResponse(
                            date.toString(), lang, script,
                            Base64.getEncoder().encodeToString(bytes),
                            "audio/wav", true, true, model, null
                    );
                } catch (Exception ex) {
                    log.warn("Failed to read cached briefing audio, regenerating: {}", ex.getMessage());
                }
            }
        }

        // 2. Enforce budget limit with graceful written fallback
        if (properties.maxEstimatedSpendInr() != null && properties.maxEstimatedSpendInr().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal spend = aiUsageRepository.sumEstimatedCostByUserId(userId);
            if (spend.compareTo(properties.maxEstimatedSpendInr()) >= 0) {
                return new BriefingResponse(
                        date.toString(), lang, script, null, null, false, false, model,
                        "Estimated AI budget limit reached. Showing written briefing instead."
                );
            }
        }

        // 3. Call Sarvam TTS with graceful written fallback on failure
        try {
            SarvamTtsResult tts = sarvamAiClient.synthesizeSpeech(script, lang, properties.ttsSpeaker());
            saveCache(user, date, lang, model, contentHash, script, tts.audioWavBytes());
            recordUsage(user, tts.model(), script.length());
            return new BriefingResponse(
                    date.toString(), lang, script,
                    Base64.getEncoder().encodeToString(tts.audioWavBytes()),
                    "audio/wav", false, true, tts.model(), null
            );
        } catch (SarvamException ex) {
            log.warn("TTS briefing unavailable, returning written fallback: {}", ex.getMessage());
            return new BriefingResponse(
                    date.toString(), lang, script, null, null, false, false, model, ex.getMessage()
            );
        }
    }

    private void saveCache(User user, LocalDate date, String lang, String model, String hash, String script, byte[] wav) {
        try {
            Path dir = Path.of(properties.briefingCacheDir());
            Files.createDirectories(dir);
            Path filePath = dir.resolve(hash + ".wav");
            Files.write(filePath, wav);

            BriefingCache entry = new BriefingCache();
            entry.setUser(user);
            entry.setBriefingDate(date);
            entry.setLanguage(lang);
            entry.setModel(model);
            entry.setContentHash(hash);
            entry.setScriptText(script);
            entry.setFilePath(filePath.toString());
            cacheRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Could not persist briefing cache file: {}", ex.getMessage());
        }
    }

    private void recordUsage(User user, String model, int charCount) {
        AiUsage usage = new AiUsage();
        usage.setUser(user);
        usage.setOperation(AiOperation.TTS_BRIEFING);
        usage.setModel(model);
        usage.setInputTokens(charCount);
        usage.setOutputTokens(0);
        usage.setAudioDurationSeconds(BigDecimal.ZERO);
        BigDecimal cost = properties.ttsCostPerThousandCharsInr()
                .multiply(BigDecimal.valueOf(charCount))
                .divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP);
        usage.setEstimatedCost(cost);
        usage.setCreatedAt(Instant.now(clock));
        aiUsageRepository.save(usage);
    }

    private String buildScript(User user, LocalDate date, ZoneId zoneId, String lang) {
        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();
        Instant now = Instant.now(clock);

        List<Task> pending = taskRepository.findByUserIdAndStatusNot(user.getId(), TaskStatus.COMPLETED);
        List<ScheduleBlock> blocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(user.getId(), dayStart, dayEnd)
                .stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED && b.getTask().getStatus() != TaskStatus.COMPLETED)
                .toList();

        int remainingCount = pending.size();
        int plannedMinutes = blocks.stream()
                .mapToInt(b -> (int) Math.max(1, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()))
                .sum();
        int capacity = (int) Math.max(0, Duration.between(user.getWorkingHoursStart(), user.getWorkingHoursEnd()).toMinutes());
        int freeMinutes = Math.max(0, capacity - plannedMinutes);

        Task highestPriority = pending.stream()
                .min(Comparator.comparingInt(t -> -priorityWeight(t.getPriority())))
                .orElse(null);

        ScheduleBlock nextBlock = blocks.stream()
                .filter(b -> !b.getEndTime().isBefore(now))
                .findFirst()
                .orElse(blocks.isEmpty() ? null : blocks.get(0));

        long urgentDeadlines = pending.stream()
                .filter(t -> t.getDeadline() != null && t.getDeadline().isBefore(now.plus(Duration.ofHours(24))))
                .count();

        String firstName = user.getName().split(" ")[0];
        if ("te-IN".equals(lang)) {
            if (remainingCount == 0) {
                return "నమస్కారం " + firstName + "! ఈరోజు మీకు మిగిలిన పనులు ఏవీ లేవు. విశ్రాంతి తీసుకోండి లేదా కొత్త పనిని జోడించండి.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("నమస్కారం ").append(firstName).append("! ");
            sb.append("మీకు ").append(remainingCount).append(" పనులు మిగిలి ఉన్నాయి. ");
            if (highestPriority != null) {
                sb.append("అత్యంత ప్రాధాన్యమైన పని ").append(highestPriority.getTitle()).append(". ");
            }
            if (nextBlock != null) {
                sb.append("తదుపరి షెడ్యూల్ పని ").append(nextBlock.getTask().getTitle()).append(". ");
            }
            if (urgentDeadlines > 0) {
                sb.append(urgentDeadlines).append(" పని గడువు త్వరలో ముగియనుంది. ");
            }
            sb.append("మీకు ఈరోజు సుమారు ").append(freeMinutes).append(" నిమిషాల ఖాళీ సమయం అందుబాటులో ఉంది.");
            return sb.toString();
        }

        if (remainingCount == 0) {
            return "Good day, " + firstName + "! You have no remaining tasks right now. Enjoy your free time or plan your next goal.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Good day, ").append(firstName).append("! ");
        sb.append("You have ").append(remainingCount).append(remainingCount == 1 ? " remaining task. " : " remaining tasks. ");
        if (highestPriority != null) {
            sb.append("Your highest priority is ").append(highestPriority.getTitle()).append(". ");
        }
        if (nextBlock != null) {
            sb.append("Start with ").append(nextBlock.getTask().getTitle()).append(" next. ");
        }
        if (urgentDeadlines > 0) {
            sb.append("You have ").append(urgentDeadlines).append(" deadline due within 24 hours. ");
        }
        sb.append("You have ").append(freeMinutes).append(" minutes of unscheduled working time remaining.");
        return sb.toString();
    }

    private int priorityWeight(TaskPriority priority) {
        if (priority == null) return 2;
        return switch (priority) {
            case URGENT -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private String resolveLanguage(BriefingRequest request, User user) {
        String lang = (request != null && request.language() != null && !request.language().isBlank())
                ? request.language().trim()
                : user.getPreferredLanguage();
        return "te-IN".equals(lang) ? "te-IN" : "en-IN";
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
