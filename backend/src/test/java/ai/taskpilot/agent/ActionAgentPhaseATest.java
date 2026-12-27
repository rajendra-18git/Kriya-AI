package ai.taskpilot.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ai.taskpilot.agent.dto.AgentExecutionResponse;
import ai.taskpilot.agent.dto.ApproveExecutionRequest;
import ai.taskpilot.agent.dto.ClarifyExecutionRequest;
import ai.taskpilot.agent.dto.CreateExecutionRequest;
import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.AgentExecution;
import ai.taskpilot.agent.entity.ExecutionStatus;
import ai.taskpilot.agent.entity.ExecutionType;
import ai.taskpilot.agent.repository.AgentExecutionRepository;
import ai.taskpilot.agent.service.ActionOrchestratorServiceImpl;
import ai.taskpilot.agent.tool.ActionToolRegistry;
import ai.taskpilot.agent.tool.DocumentDraftTool;
import ai.taskpilot.agent.tool.EmailDraftTool;
import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.ai.service.TaskExtractionServiceImpl;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ActionAgentPhaseATest {

    private SarvamAiClient sarvamAiClient;
    private AgentExecutionRepository executionRepository;
    private TaskRepository taskRepository;
    private UserRepository userRepository;
    private AiUsageRepository aiUsageRepository;
    private AiRateLimiter rateLimiter;
    private ObjectMapper objectMapper;
    private Clock clock;
    private SarvamProperties properties;
    private ActionToolRegistry registry;
    private ActionOrchestratorServiceImpl orchestrator;
    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        sarvamAiClient = mock(SarvamAiClient.class);
        executionRepository = mock(AgentExecutionRepository.class);
        taskRepository = mock(TaskRepository.class);
        userRepository = mock(UserRepository.class);
        aiUsageRepository = mock(AiUsageRepository.class);
        rateLimiter = mock(AiRateLimiter.class);
        objectMapper = new ObjectMapper();
        clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        properties = new SarvamProperties(
                "test-key", "https://api.sarvam.ai", "saaras:v4", "sarvam-105b",
                "bulbul:v4-flash", "simran_en_customer", 5000, 20000, 900, 0.1,
                50, 10, new BigDecimal("15.00"), new BigDecimal("60.00"),
                new BigDecimal("0.49"), new BigDecimal("2.00"), "cache/briefings", 30, new BigDecimal("50.00")
        );

        EmailDraftTool emailTool = new EmailDraftTool(sarvamAiClient, objectMapper);
        DocumentDraftTool docTool = new DocumentDraftTool(sarvamAiClient, objectMapper);
        registry = new ActionToolRegistry(List.of(emailTool, docTool));

        orchestrator = new ActionOrchestratorServiceImpl(
                registry, executionRepository, taskRepository, userRepository,
                aiUsageRepository, sarvamAiClient, rateLimiter, properties, objectMapper, clock
        );

        userId = UUID.randomUUID();
        user = new User();
        user.setId(userId);
        user.setName("Raj");
        user.setEmail("raj@kriya.ai");
        user.setPreferredLanguage("en-IN");
        user.setTimezone("Asia/Kolkata");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(aiUsageRepository.sumEstimatedCostByUserId(any())).thenReturn(BigDecimal.ZERO);
        when(executionRepository.save(any(AgentExecution.class))).thenAnswer(inv -> {
            AgentExecution e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(UUID.randomUUID());
            }
            return e;
        });
    }

    @Test
    void registryListsImplementedAndPlannedToolsAndRejectsUnsupported() {
        List<ToolDefinitionResponse> tools = registry.listAllDefinitions();
        assertTrue(tools.stream().anyMatch(t -> t.actionType() == ActionType.DRAFT_EMAIL && t.implemented()));
        assertTrue(tools.stream().anyMatch(t -> t.actionType() == ActionType.DRAFT_DOCUMENT && t.implemented()));
        assertTrue(tools.stream().anyMatch(t -> t.actionType() == ActionType.CREATE_CALENDAR_EVENT && !t.implemented()));

        assertThrows(ApiException.class, () -> registry.requireTool(ActionType.NONE));
        assertThrows(ApiException.class, () -> registry.requireTool(ActionType.CREATE_CALENDAR_EVENT));
    }

    @Test
    void missingEmailInputTransitionsToNeedsInputWithoutCallingSarvam() {
        when(executionRepository.findFirstByUserIdAndDedupKeyAndStatusInAndCreatedAtAfterOrderByCreatedAtDesc(
                any(), anyString(), any(), any())).thenReturn(Optional.empty());

        AgentExecutionResponse resp = orchestrator.createAndRunExecution(
                userId,
                new CreateExecutionRequest(null, ActionType.DRAFT_EMAIL, "Professor ki leave email draft cheyali", Map.of(), null)
        );

        assertEquals(ExecutionStatus.NEEDS_INPUT, resp.status());
        assertEquals(2, resp.missingFields().size());
        verify(sarvamAiClient, never()).chatJsonCompletion(anyString(), anyString(), any());
    }

    @Test
    void clarifyThenApproveGeneratesEmailAndRespectsTaskCompletionOptIn() {
        UUID taskId = UUID.randomUUID();
        Task task = new Task();
        task.setId(taskId);
        task.setUser(user);
        task.setTitle("Draft leave email to professor");
        task.setStatus(TaskStatus.TODO);
        when(taskRepository.findByIdAndUserId(taskId, userId)).thenReturn(Optional.of(task));

        AgentExecution pending = new AgentExecution();
        pending.setId(UUID.randomUUID());
        pending.setUser(user);
        pending.setTask(task);
        pending.setActionType(ActionType.DRAFT_EMAIL);
        pending.setStatus(ExecutionStatus.NEEDS_INPUT);
        pending.setInputParameters("{}");
        when(executionRepository.findByIdAndUserId(pending.getId(), userId)).thenReturn(Optional.of(pending));

        String fakeDraftJson = """
                {
                  "subject": "Leave Request for [Date]",
                  "body": "Respected Professor,\\nI kindly request leave on [Date].\\nSincerely,\\n[Your Name]",
                  "missingFacts": ["Exact leave date", "Your name"]
                }
                """;
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), any()))
                .thenReturn(new SarvamChatResult("sarvam-105b", fakeDraftJson, 120, 80));

        AgentExecutionResponse awaiting = orchestrator.clarifyExecution(
                userId,
                pending.getId(),
                new ClarifyExecutionRequest(Map.of("recipient", "Professor", "purpose", "1-day leave request", "language", "en-IN"), null)
        );

        assertEquals(ExecutionStatus.AWAITING_APPROVAL, awaiting.status());
        assertEquals("Leave Request for [Date]", awaiting.outputContent().get("subject"));
        assertEquals(Boolean.FALSE, awaiting.outputContent().get("sent"));
        assertEquals(TaskStatus.TODO, task.getStatus()); // NEVER auto-completed!

        // Approve WITHOUT completing the linked task
        AgentExecutionResponse approved = orchestrator.approveExecution(
                userId,
                pending.getId(),
                new ApproveExecutionRequest(true, null, false)
        );
        assertEquals(ExecutionStatus.APPROVED, approved.status());
        assertNotNull(approved.approvedAt());
        assertEquals(TaskStatus.TODO, task.getStatus());
    }

    @Test
    void duplicateExecutionReturnsExistingRecordWithoutSecondAiCall() {
        AgentExecution existing = new AgentExecution();
        existing.setId(UUID.randomUUID());
        existing.setUser(user);
        existing.setActionType(ActionType.DRAFT_DOCUMENT);
        existing.setStatus(ExecutionStatus.AWAITING_APPROVAL);
        existing.setInputParameters("{\"topic\":\"DBMS\",\"documentType\":\"report_outline\"}");
        existing.setOutputContent("{\"title\":\"DBMS Outline\",\"markdown\":\"# DBMS\"}");

        when(executionRepository.findFirstByUserIdAndDedupKeyAndStatusInAndCreatedAtAfterOrderByCreatedAtDesc(
                any(), anyString(), any(), any())).thenReturn(Optional.of(existing));

        AgentExecutionResponse resp = orchestrator.createAndRunExecution(
                userId,
                new CreateExecutionRequest(null, ActionType.DRAFT_DOCUMENT, "DBMS outline", Map.of("topic", "DBMS", "documentType", "report_outline"), "idem-123")
        );

        assertEquals(existing.getId(), resp.id());
        verify(sarvamAiClient, never()).chatJsonCompletion(anyString(), anyString(), any());
    }

    @Test
    void crossUserExecutionAccessIsRejected() {
        UUID otherUserId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        when(executionRepository.findByIdAndUserId(execId, otherUserId)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> orchestrator.getExecution(otherUserId, execId));
        assertEquals(404, ex.getStatus().value());
    }

    @Test
    void malformedEmailJsonFromModelFailsGracefully() {
        when(executionRepository.findFirstByUserIdAndDedupKeyAndStatusInAndCreatedAtAfterOrderByCreatedAtDesc(
                any(), anyString(), any(), any())).thenReturn(Optional.empty());
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), any()))
                .thenReturn(new SarvamChatResult("sarvam-105b", "not valid json {{{", 50, 20));

        assertThrows(ApiException.class, () -> orchestrator.createAndRunExecution(
                userId,
                new CreateExecutionRequest(null, ActionType.DRAFT_EMAIL, "Email prof", Map.of("recipient", "Prof", "purpose", "Leave"), null)
        ));
        verify(sarvamAiClient, times(1)).chatJsonCompletion(anyString(), anyString(), any());
    }

    @Test
    void combinedExtractionClassifiesMixedTeluguEnglishTasksInSingleCall() {
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        TaskExtractionServiceImpl extraction = new TaskExtractionServiceImpl(
                sarvamAiClient, aiUsageRepository, userRepository, rateLimiter,
                properties, objectMapper, clock, "Asia/Kolkata"
        );

        String responseJson = """
                {
                  "tasks": [
                    {
                      "title": "Practice Java",
                      "description": "Practice Java concepts",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "MORNING",
                      "priority": "MEDIUM",
                      "estimatedDurationMinutes": 45,
                      "durationEstimated": true,
                      "subtasks": ["Revise arrays"],
                      "executionType": "HUMAN_ONLY",
                      "actionType": "NONE",
                      "executionReason": "Hands-on practice requires the user.",
                      "requiresAdditionalInput": false,
                      "missingInformation": []
                    },
                    {
                      "title": "Draft leave email to professor",
                      "description": "Draft a polite leave request email",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "ANY",
                      "priority": "HIGH",
                      "estimatedDurationMinutes": 10,
                      "durationEstimated": true,
                      "subtasks": [],
                      "executionType": "AI_EXECUTABLE",
                      "actionType": "DRAFT_EMAIL",
                      "executionReason": "Kriya can generate an editable draft.",
                      "requiresAdditionalInput": true,
                      "missingInformation": ["Exact leave date", "Reason for leave"]
                    }
                  ],
                  "clarifications": []
                }
                """;
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), any()))
                .thenReturn(new SarvamChatResult("sarvam-105b", responseJson, 200, 150));

        ExtractTasksResponse res = extraction.extractTasks(
                userId, "Asia/Kolkata",
                new ExtractTasksRequest("Repu morning Java practice cheyali, professor ki leave email draft cheyali.", null, null)
        );

        assertEquals(2, res.tasks().size());
        assertEquals(ExecutionType.HUMAN_ONLY, res.tasks().get(0).executionType());
        assertEquals(ActionType.NONE, res.tasks().get(0).actionType());
        assertEquals(ExecutionType.AI_EXECUTABLE, res.tasks().get(1).executionType());
        assertEquals(ActionType.DRAFT_EMAIL, res.tasks().get(1).actionType());
        assertTrue(res.tasks().get(1).requiresAdditionalInput());
        assertFalse(res.tasks().get(1).missingInformation().isEmpty());
        verify(sarvamAiClient, times(1)).chatJsonCompletion(anyString(), anyString(), any());
    }
}
