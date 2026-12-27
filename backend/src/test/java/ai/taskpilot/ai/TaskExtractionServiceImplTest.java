package ai.taskpilot.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.entity.AiUsage;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.ai.service.TaskExtractionServiceImpl;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.exception.SarvamException;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskSource;
import ai.taskpilot.task.entity.TimeWindow;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class TaskExtractionServiceImplTest {

    @Mock private SarvamAiClient sarvamAiClient;
    @Mock private AiUsageRepository aiUsageRepository;
    @Mock private UserRepository userRepository;

    private TaskExtractionServiceImpl service;
    private Clock fixedClock;
    private UUID userId;

    @BeforeEach
    void setUp() {
        // 2026-12-25 18:40 UTC == 2026-12-26 00:10 IST (tests timezone-aware relative date resolution!)
        fixedClock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        userId = UUID.randomUUID();
        SarvamProperties props = new SarvamProperties(
                "test-key", "https://api.sarvam.ai", "saaras:v4", "sarvam-105b", "bulbul:v4-flash",
                "simran_en_customer", 5000, 20000, 900, 0.1, 50, 20,
                new BigDecimal("15.00"), new BigDecimal("60.00"),
                new BigDecimal("0.49"), new BigDecimal("2.00"),
                "target/test-cache", 30, new BigDecimal("50.00")
        );
        AiRateLimiter limiter = new AiRateLimiter(props, fixedClock);
        service = new TaskExtractionServiceImpl(
                sarvamAiClient, aiUsageRepository, userRepository, limiter,
                props, new ObjectMapper(), fixedClock, "Asia/Kolkata"
        );
    }

    @Test
    void extractsMixedLanguageTasksAndRecordsUsage() {
        User user = new User();
        user.setId(userId);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);

        String aiJson = """
                {
                  "tasks": [
                    {
                      "title": "Practice Java",
                      "description": "Practice Java programming",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "MORNING",
                      "priority": "MEDIUM",
                      "estimatedDurationMinutes": 45,
                      "durationEstimated": true,
                      "subtasks": ["Revise Java concepts", "Solve practice problems"]
                    },
                    {
                      "title": "Complete project",
                      "description": "Work on completing the project",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "EVENING",
                      "priority": "HIGH",
                      "estimatedDurationMinutes": 90,
                      "durationEstimated": true,
                      "subtasks": ["Finish pending requirements", "Test the project"]
                    }
                  ],
                  "clarifications": []
                }
                """;
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", aiJson, 400, 200));

        ExtractTasksResponse res = service.extractTasks(
                userId, "Asia/Kolkata",
                new ExtractTasksRequest("Repu morning Java practice cheyali, evening project complete cheyali.", TaskSource.AI_TEXT, null)
        );

        assertThat(res.tasks()).hasSize(2);
        assertThat(res.tasks().get(0).title()).isEqualTo("Practice Java");
        assertThat(res.tasks().get(0).preferredDate()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(res.tasks().get(0).preferredTimeWindow()).isEqualTo(TimeWindow.MORNING);
        assertThat(res.tasks().get(0).deadline()).isNull();
        assertThat(res.tasks().get(0).durationEstimated()).isTrue();
        assertThat(res.tasks().get(1).priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(res.clarifications()).isEmpty();

        ArgumentCaptor<AiUsage> usageCaptor = ArgumentCaptor.forClass(AiUsage.class);
        verify(aiUsageRepository).save(usageCaptor.capture());
        assertThat(usageCaptor.getValue().getInputTokens()).isEqualTo(400);
        assertThat(usageCaptor.getValue().getOutputTokens()).isEqualTo(200);
        assertThat(usageCaptor.getValue().getEstimatedCost()).isEqualByComparingTo("0.018000");
    }

    @Test
    void extractsEnglishAndTeluguScriptTasksAndPreservesClarifications() {
        User user = new User();
        user.setId(userId);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);

        String aiJson = """
                {
                  "tasks": [
                    {
                      "title": "Submit report",
                      "description": "Submit the weekly report",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "ANY",
                      "priority": "URGENT",
                      "estimatedDurationMinutes": 30,
                      "durationEstimated": true,
                      "subtasks": ["Finalize summary"]
                    }
                  ],
                  "clarifications": ["What time should the report be submitted?"]
                }
                """;
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", aiJson, 250, 120));

        ExtractTasksResponse res = service.extractTasks(
                userId, "Asia/Kolkata",
                new ExtractTasksRequest("రేపు రిపోర్ట్ సబ్మిట్ చేయాలి", TaskSource.AI_TEXT, null)
        );

        assertThat(res.tasks()).hasSize(1);
        assertThat(res.tasks().get(0).priority()).isEqualTo(TaskPriority.URGENT);
        assertThat(res.clarifications()).containsExactly("What time should the report be submitted?");
    }

    @Test
    void resolvesRelativeDateUsingUserTimezone() {
        // 2026-12-25 20:00 UTC is already 2026-12-26 01:30 IST
        Clock lateUtcClock = Clock.fixed(Instant.parse("2026-12-25T20:00:00Z"), ZoneOffset.UTC);
        SarvamProperties props = new SarvamProperties(
                "test-key", "https://api.sarvam.ai", "saaras:v4", "sarvam-105b", "bulbul:v4-flash",
                "simran_en_customer", 5000, 20000, 900, 0.1, 50, 20,
                new BigDecimal("15.00"), new BigDecimal("60.00"),
                new BigDecimal("0.49"), new BigDecimal("2.00"),
                "target/test-cache", 30, new BigDecimal("50.00")
        );
        TaskExtractionServiceImpl tzService = new TaskExtractionServiceImpl(
                sarvamAiClient, aiUsageRepository, userRepository, new AiRateLimiter(props, lateUtcClock),
                props, new ObjectMapper(), lateUtcClock, "Asia/Kolkata"
        );
        User user = new User();
        user.setId(userId);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", "{\"tasks\":[],\"clarifications\":[]}", 10, 5));

        tzService.extractTasks(userId, "Asia/Kolkata", new ExtractTasksRequest("Read book tomorrow", TaskSource.AI_TEXT, null));

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(sarvamAiClient).chatJsonCompletion(promptCaptor.capture(), anyString(), anyMap());
        assertThat(promptCaptor.getValue()).contains("Current local date: 2026-12-26");
        assertThat(promptCaptor.getValue()).contains("Tomorrow (2026-12-27)").contains("repu (te)");
    }

    @Test
    void rejectsInvalidJsonFromAi() {
        User user = new User();
        user.setId(userId);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", "not-valid-json{{{", 50, 10));

        assertThatThrownBy(() -> service.extractTasks(
                userId, "Asia/Kolkata", new ExtractTasksRequest("Test", TaskSource.AI_TEXT, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("invalid JSON");
    }

    @Test
    void rejectsMissingTasksArray() {
        User user = new User();
        user.setId(userId);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", "{\"items\":[]}", 50, 10));

        assertThatThrownBy(() -> service.extractTasks(
                userId, "Asia/Kolkata", new ExtractTasksRequest("Test", TaskSource.AI_TEXT, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("tasks");
    }

    @Test
    void enforcesDailyUsageLimit() {
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(50L);

        assertThatThrownBy(() -> service.extractTasks(
                userId, "Asia/Kolkata", new ExtractTasksRequest("Plan tomorrow", TaskSource.AI_TEXT, null)))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void propagatesSarvamApiFailuresCleanly() {
        when(aiUsageRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenThrow(new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, "SARVAM_CREDITS_EXHAUSTED", "Credits exhausted"));

        assertThatThrownBy(() -> service.extractTasks(
                userId, "Asia/Kolkata", new ExtractTasksRequest("Do homework", TaskSource.AI_TEXT, null)))
                .isInstanceOf(SarvamException.class)
                .hasMessageContaining("Credits exhausted");
    }

    @Test
    void rejectsBlankInputText() {
        assertThatThrownBy(() -> service.extractTasks(
                userId, "Asia/Kolkata", new ExtractTasksRequest("   ", TaskSource.AI_TEXT, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("required");
    }
}
