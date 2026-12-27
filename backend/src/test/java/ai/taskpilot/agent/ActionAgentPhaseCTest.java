package ai.taskpilot.agent;

import ai.taskpilot.agent.dto.AgentOverviewResponse;
import ai.taskpilot.agent.dto.NextActionRecommendation;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.AgentExecution;
import ai.taskpilot.agent.entity.ExecutionStatus;
import ai.taskpilot.agent.entity.ExecutionType;
import ai.taskpilot.agent.repository.AgentExecutionRepository;
import ai.taskpilot.agent.service.ActionOrchestratorServiceImpl;
import ai.taskpilot.agent.tool.ActionToolRegistry;
import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.mapper.TaskMapper;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActionAgentPhaseCTest {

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
    void overviewReturnsRealDatabaseCountsWithoutAiCalls() {
        UUID userId = UUID.randomUUID();
        AgentExecutionRepository execRepo = mock(AgentExecutionRepository.class);
        SarvamAiClient sarvam = mock(SarvamAiClient.class);

        when(execRepo.countByUserIdAndStatus(userId, ExecutionStatus.AWAITING_APPROVAL)).thenReturn(2L);
        when(execRepo.countByUserIdAndStatus(userId, ExecutionStatus.APPROVED)).thenReturn(5L);
        when(execRepo.countByUserIdAndStatus(userId, ExecutionStatus.NEEDS_INPUT)).thenReturn(1L);
        when(execRepo.countByUserIdAndStatus(userId, ExecutionStatus.FAILED)).thenReturn(0L);
        when(execRepo.countByUserIdAndStatus(userId, ExecutionStatus.RUNNING)).thenReturn(0L);

        ActionOrchestratorServiceImpl service = new ActionOrchestratorServiceImpl(
                new ActionToolRegistry(List.of()), execRepo, mock(TaskRepository.class),
                mock(UserRepository.class), mock(AiUsageRepository.class), sarvam,
                new AiRateLimiter(props(), fixedClock), props(), new ObjectMapper(),
                fixedClock, mock(ScheduleBlockRepository.class), new TaskMapper(fixedClock)
        );

        AgentOverviewResponse overview = service.getOverview(userId);
        assertEquals(2L, overview.awaitingApproval());
        assertEquals(5L, overview.approved());
        assertEquals(1L, overview.needsInput());
        assertEquals(8L, overview.total());
        verifyNoInteractions(sarvam);
    }

    @Test
    void nextActionPrioritizesPendingApprovalThenAiExecutableTask() {
        UUID userId = UUID.randomUUID();
        AgentExecutionRepository execRepo = mock(AgentExecutionRepository.class);
        TaskRepository taskRepo = mock(TaskRepository.class);
        SarvamAiClient sarvam = mock(SarvamAiClient.class);

        ActionOrchestratorServiceImpl service = new ActionOrchestratorServiceImpl(
                new ActionToolRegistry(List.of()), execRepo, taskRepo,
                mock(UserRepository.class), mock(AiUsageRepository.class), sarvam,
                new AiRateLimiter(props(), fixedClock), props(), new ObjectMapper(),
                fixedClock, mock(ScheduleBlockRepository.class), new TaskMapper(fixedClock)
        );

        // Case 1: Pending approval wins
        AgentExecution awaiting = new AgentExecution();
        awaiting.setId(UUID.randomUUID());
        awaiting.setActionType(ActionType.DRAFT_EMAIL);
        awaiting.setStatus(ExecutionStatus.AWAITING_APPROVAL);
        when(execRepo.findByUserIdAndStatusOrderByCreatedAtDesc(userId, ExecutionStatus.AWAITING_APPROVAL))
                .thenReturn(List.of(awaiting));

        NextActionRecommendation r1 = service.getNextAction(userId);
        assertEquals("REVIEW_RESULT", r1.recommendationType());
        assertEquals("Review Result", r1.ctaLabel());

        // Case 2: No pending approvals/inputs -> urgent AI_EXECUTABLE task wins
        when(execRepo.findByUserIdAndStatusOrderByCreatedAtDesc(userId, ExecutionStatus.AWAITING_APPROVAL))
                .thenReturn(List.of());
        when(execRepo.findByUserIdAndStatusOrderByCreatedAtDesc(userId, ExecutionStatus.NEEDS_INPUT))
                .thenReturn(List.of());

        Task humanTask = new Task();
        humanTask.setId(UUID.randomUUID());
        humanTask.setTitle("Practice Java");
        humanTask.setPriority(TaskPriority.MEDIUM);
        humanTask.setStatus(TaskStatus.TODO);
        humanTask.setExecutionType(ExecutionType.HUMAN_ONLY);
        humanTask.setActionType(ActionType.NONE);
        humanTask.setEstimatedDurationMinutes(45);

        Task aiTask = new Task();
        aiTask.setId(UUID.randomUUID());
        aiTask.setTitle("Draft Leave Email");
        aiTask.setPriority(TaskPriority.HIGH);
        aiTask.setStatus(TaskStatus.TODO);
        aiTask.setExecutionType(ExecutionType.AI_EXECUTABLE);
        aiTask.setActionType(ActionType.DRAFT_EMAIL);
        aiTask.setEstimatedDurationMinutes(10);

        when(taskRepo.findByUserIdAndStatusNot(userId, TaskStatus.COMPLETED))
                .thenReturn(List.of(humanTask, aiTask));

        NextActionRecommendation r2 = service.getNextAction(userId);
        assertEquals("EXECUTE_WITH_KRIYA", r2.recommendationType());
        assertEquals("Draft Leave Email", r2.title());
        assertEquals("/agent", r2.targetRoute());

        verifyNoInteractions(sarvam);
    }
}
