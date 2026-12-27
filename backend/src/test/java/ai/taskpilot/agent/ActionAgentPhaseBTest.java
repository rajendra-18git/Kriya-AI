package ai.taskpilot.agent;

import ai.taskpilot.agent.dto.ActionRequest;
import ai.taskpilot.agent.dto.ActionResult;
import ai.taskpilot.agent.dto.ApplySubtasksRequest;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.AgentExecution;
import ai.taskpilot.agent.entity.ExecutionStatus;
import ai.taskpilot.agent.repository.AgentExecutionRepository;
import ai.taskpilot.agent.service.ActionOrchestratorServiceImpl;
import ai.taskpilot.agent.tool.ActionTool;
import ai.taskpilot.agent.tool.ActionToolRegistry;
import ai.taskpilot.agent.tool.CalendarEventTool;
import ai.taskpilot.agent.tool.DocumentDraftTool;
import ai.taskpilot.agent.tool.EmailDraftTool;
import ai.taskpilot.agent.tool.StudyGuideTool;
import ai.taskpilot.agent.tool.SummarizationTool;
import ai.taskpilot.agent.tool.TaskBreakdownTool;
import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.subtask.entity.Subtask;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.mapper.TaskMapper;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ActionAgentPhaseBTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-25T05:00:00Z"), ZoneOffset.UTC);

    private SarvamProperties props() {
        return new SarvamProperties(
                "test-key", "https://api.sarvam.ai", "saaras:v4", "sarvam-105b",
                "bulbul:v4-flash", "anushka", 5000, 10000, 1200, 0.2, 500, 100,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN,
                "./target/test-briefing-cache", 30, BigDecimal.valueOf(500)
        );
    }

    @Test
    void registryIncludesAllSixPhaseAAndPhaseBTools() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        ActionToolRegistry registry = new ActionToolRegistry(List.of(
                new EmailDraftTool(client, objectMapper),
                new DocumentDraftTool(client, objectMapper),
                new TaskBreakdownTool(client, objectMapper),
                new StudyGuideTool(client, objectMapper),
                new SummarizationTool(client, objectMapper),
                new CalendarEventTool()
        ));

        for (ActionType type : List.of(
                ActionType.DRAFT_EMAIL,
                ActionType.DRAFT_DOCUMENT,
                ActionType.BREAK_DOWN_TASK,
                ActionType.CREATE_STUDY_GUIDE,
                ActionType.SUMMARIZE_TEXT,
                ActionType.CREATE_CALENDAR_EVENT
        )) {
            assertTrue(registry.isImplemented(type), "Expected registered tool: " + type);
        }
        assertEquals(6, registry.listAllDefinitions().size());
    }

    @Test
    void taskBreakdownToolGeneratesOrderedSubtasksAndFirstAction() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        when(client.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult(
                        "sarvam-105b",
                        """
                        {
                          "title": "Complete Java Project",
                          "subtasks": [
                            {"title": "Review project requirements", "estimatedDurationMinutes": 15, "order": 1},
                            {"title": "Identify unfinished modules", "estimatedDurationMinutes": 20, "order": 2}
                          ],
                          "recommendedFirstAction": "Review project requirements.",
                          "totalEstimatedMinutes": 35,
                          "clarifications": []
                        }
                        """,
                        100, 80
                ));

        TaskBreakdownTool tool = new TaskBreakdownTool(client, objectMapper);
        ActionResult res = tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.BREAK_DOWN_TASK,
                "Na Java project complete cheyali but ekkada start cheyalo teliyatledu",
                "en-IN", "Asia/Kolkata",
                Map.of("taskTitle", "Complete Java Project")
        ));

        assertFalse(res.deterministic());
        assertEquals(35, res.outputContent().get("totalEstimatedMinutes"));
        assertEquals(true, res.outputContent().get("durationEstimated"));
        assertEquals("Review project requirements.", res.outputContent().get("recommendedFirstAction"));
    }

    @Test
    void applySubtasksAppendsWithoutOverwritingAndEnforcesOwnership() {
        UUID userId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();

        Task task = new Task();
        task.setId(taskId);
        task.setTitle("Java Project");
        task.setPriority(TaskPriority.HIGH);
        task.setStatus(TaskStatus.TODO);
        Subtask existing = new Subtask();
        existing.setTitle("Existing subtask");
        existing.setDisplayOrder(0);
        task.getSubtasks().add(existing);

        AgentExecution exec = new AgentExecution();
        exec.setId(execId);
        exec.setActionType(ActionType.BREAK_DOWN_TASK);
        exec.setStatus(ExecutionStatus.AWAITING_APPROVAL);
        exec.setTask(task);

        AgentExecutionRepository execRepo = mock(AgentExecutionRepository.class);
        TaskRepository taskRepo = mock(TaskRepository.class);
        when(execRepo.findByIdAndUserId(execId, userId)).thenReturn(Optional.of(exec));
        when(taskRepo.findByIdAndUserId(taskId, userId)).thenReturn(Optional.of(task));
        when(taskRepo.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(execRepo.save(any(AgentExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        ActionOrchestratorServiceImpl service = new ActionOrchestratorServiceImpl(
                new ActionToolRegistry(List.of(new CalendarEventTool())),
                execRepo, taskRepo, mock(UserRepository.class), mock(AiUsageRepository.class),
                mock(SarvamAiClient.class), new AiRateLimiter(props(), fixedClock),
                props(), objectMapper, fixedClock, mock(ScheduleBlockRepository.class), new TaskMapper(fixedClock)
        );

        TaskResponse updated = service.applySubtasks(userId, execId, new ApplySubtasksRequest(
                taskId, List.of("Review requirements", "Write unit tests"), false
        ));

        assertEquals(3, updated.subtasks().size());
        assertEquals("Existing subtask", updated.subtasks().get(0).title());
        assertEquals(ExecutionStatus.APPROVED, exec.getStatus());

        // Cross-user access rejected
        UUID otherUser = UUID.randomUUID();
        assertThrows(ApiException.class, () ->
                service.applySubtasks(otherUser, execId, new ApplySubtasksRequest(taskId, List.of("Hack"), false)));
    }

    @Test
    void studyGuideToolSupportsQuizFlashcardsAndSyllabusClarification() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        when(client.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult(
                        "sarvam-105b",
                        """
                        {
                          "title": "DBMS Normalization",
                          "summary": "Organizes tables to reduce redundancy.",
                          "concepts": ["1NF", "2NF", "3NF"],
                          "examples": ["Split Orders table"],
                          "practiceQuestions": ["What is 3NF?"],
                          "flashcards": [{"front": "1NF", "back": "Atomic values"}],
                          "checklist": ["Revise 1NF-3NF"],
                          "quiz": [{"question": "Which normal form removes transitive dependency?", "options": ["1NF","2NF","3NF","0NF"], "correctIndex": 99, "explanation": "3NF removes transitive dependencies."}],
                          "suggestedTasks": ["Solve 5 normalization problems"],
                          "clarifications": ["Share your syllabus for exact alignment."]
                        }
                        """,
                        120, 150
                ));

        StudyGuideTool tool = new StudyGuideTool(client, objectMapper);
        ActionResult res = tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.CREATE_STUDY_GUIDE,
                "Repu DBMS exam undi. Normalization easy ga explain chey",
                "en-IN", "Asia/Kolkata",
                Map.of("topic", "DBMS Normalization", "mode", "explain_and_practice")
        ));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> quiz = (List<Map<String, Object>>) res.outputContent().get("quiz");
        assertEquals(1, quiz.size());
        assertEquals(3, quiz.get(0).get("correctIndex"), "Out-of-bounds correctIndex must be clamped safely");
    }

    @Test
    void summarizationToolPreservesNullDeadlinesAndRejectsOversizedInput() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        when(client.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult(
                        "sarvam-105b",
                        """
                        {
                          "title": "Project Meeting Summary",
                          "summary": "Focused on auth testing and demo prep.",
                          "keyPoints": ["Auth needs tests"],
                          "actionItems": [{"title": "Test authentication", "deadline": null, "estimatedDurationMinutes": 30}],
                          "missingInformation": ["Demo date not mentioned"]
                        }
                        """,
                        90, 60
                ));

        SummarizationTool tool = new SummarizationTool(client, objectMapper);
        ActionResult res = tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.SUMMARIZE_TEXT, null, "en-IN", "Asia/Kolkata",
                Map.of("sourceText", "We discussed testing the auth module and preparing the demo workflow.")
        ));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) res.outputContent().get("actionItems");
        assertEquals(1, items.size());
        assertNull(items.get(0).get("deadline"));

        assertThrows(ApiException.class, () -> tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.SUMMARIZE_TEXT, null, "en-IN", "Asia/Kolkata",
                Map.of("sourceText", "a".repeat(8001))
        )));
    }

    @Test
    void calendarEventToolCreatesValidUnicodeEscapedIcsWithoutAiCalls() {
        CalendarEventTool tool = new CalendarEventTool();
        ActionResult res = tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.CREATE_CALENDAR_EVENT, null, "te-IN", "Asia/Kolkata",
                Map.of(
                        "title", "Java ప్రాక్టీస్; Module 1, Part 2",
                        "date", "2026-12-26",
                        "startTime", "09:00",
                        "durationMinutes", "45",
                        "description", "Line 1\nLine 2",
                        "reminderMinutes", "15"
                )
        ));

        assertTrue(res.deterministic());
        assertEquals(0, res.inputTokens());
        String ics = String.valueOf(res.outputContent().get("icsContent"));
        assertTrue(ics.contains("BEGIN:VCALENDAR"));
        assertTrue(ics.contains("SUMMARY:Java ప్రాక్టీస్\\; Module 1\\, Part 2"));
        assertTrue(ics.contains("DESCRIPTION:Line 1\\nLine 2"));
        assertTrue(ics.contains("TRIGGER:-PT15M"));
        assertTrue(ics.contains("END:VCALENDAR"));

        // Invalid end <= start rejected
        assertThrows(ApiException.class, () -> tool.execute(new ActionRequest(
                UUID.randomUUID(), null, ActionType.CREATE_CALENDAR_EVENT, null, "en-IN", "Asia/Kolkata",
                Map.of("title", "Bad Event", "date", "2026-12-26", "startTime", "10:00", "endTime", "09:00")
        )));
    }

    @Test
    void exportDailyScheduleIcsExportsConfirmedBlocks() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setTimezone("Asia/Kolkata");

        Task task = new Task();
        task.setTitle("DBMS Revision");
        task.setDescription("Normalization notes");

        ScheduleBlock block = new ScheduleBlock();
        block.setId(UUID.randomUUID());
        block.setTask(task);
        block.setStartTime(Instant.parse("2026-12-26T03:30:00Z"));
        block.setEndTime(Instant.parse("2026-12-26T04:15:00Z"));
        block.setStatus(ScheduleBlockStatus.PLANNED);

        UserRepository userRepo = mock(UserRepository.class);
        ScheduleBlockRepository blockRepo = mock(ScheduleBlockRepository.class);
        when(userRepo.findById(userId)).thenReturn(Optional.of(user));
        when(blockRepo.findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(eq(userId), any(), any()))
                .thenReturn(List.of(block));

        ActionOrchestratorServiceImpl service = new ActionOrchestratorServiceImpl(
                new ActionToolRegistry(List.of(new CalendarEventTool())),
                mock(AgentExecutionRepository.class), mock(TaskRepository.class), userRepo,
                mock(AiUsageRepository.class), mock(SarvamAiClient.class),
                new AiRateLimiter(props(), fixedClock), props(), objectMapper, fixedClock,
                blockRepo, new TaskMapper(fixedClock)
        );

        ActionTool.DownloadPayload payload = service.exportDailyScheduleIcs(userId, LocalDate.of(2026, 12, 26));
        assertEquals("text/calendar; charset=UTF-8", payload.contentType());
        assertTrue(payload.filename().endsWith(".ics"));
        String ics = new String(payload.bytes(), StandardCharsets.UTF_8);
        assertTrue(ics.contains("SUMMARY:DBMS Revision"));
        assertTrue(ics.contains("BEGIN:VEVENT"));
    }
}
