package ai.taskpilot.language;

import ai.taskpilot.agent.dto.ActionRequest;
import ai.taskpilot.agent.dto.ActionResult;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.tool.EmailDraftTool;
import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.dto.SarvamSttResult;
import ai.taskpilot.ai.dto.TranscribeResponse;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.ai.service.SpeechToTextServiceImpl;
import ai.taskpilot.ai.service.TaskExtractionServiceImpl;
import ai.taskpilot.briefing.dto.BriefingRequest;
import ai.taskpilot.briefing.dto.BriefingResponse;
import ai.taskpilot.briefing.repository.BriefingCacheRepository;
import ai.taskpilot.briefing.service.BriefingServiceImpl;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskSource;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PanIndianMultilingualTest {

    private final LanguageRegistry registry = new LanguageRegistry();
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
    void registryReflectsOfficialSarvamModelCapabilities() {
        assertEquals(24, registry.listAll().size(), "23 Saaras languages + Auto Detect");
        assertEquals(24, registry.listSpeechSupported().size());
        assertEquals(11, registry.listLlmSupported().size());
        assertEquals(11, registry.listTtsSupported().size());

        // Odia code alias normalization
        assertTrue(registry.isTtsSupported("od-IN"));
        assertEquals("od-IN", registry.findByCode("or-IN").orElseThrow().code());

        // RTL scripts accurately marked
        assertTrue(registry.findByCode("ur-IN").orElseThrow().isRtl());
        assertTrue(registry.findByCode("ks-IN").orElseThrow().isRtl());
        assertTrue(registry.findByCode("sd-IN").orElseThrow().isRtl());
        assertFalse(registry.findByCode("ta-IN").orElseThrow().isRtl());

        // Spoken fallback for non-Bulbul languages
        assertEquals("hi-IN", registry.getTtsFallbackLanguage("ur-IN"));
        assertEquals("bn-IN", registry.getTtsFallbackLanguage("as-IN"));
    }

    @Test
    void sttAutoDetectAndRejectsUnsupportedCode() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        AiUsageRepository usageRepo = mock(AiUsageRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        when(userRepo.getReferenceById(userId)).thenReturn(user);
        when(client.transcribeAudio(any(), any(), eq("unknown"), eq("codemix")))
                .thenReturn(new SarvamSttResult("saaras:v4", "Naalai morning DBMS revise pannanum", "ta-IN"));

        SpeechToTextServiceImpl service = new SpeechToTextServiceImpl(
                client, usageRepo, userRepo, new AiRateLimiter(props(), fixedClock), props(), registry, fixedClock
        );
        MockMultipartFile file = new MockMultipartFile("file", "voice.webm", "audio/webm", new byte[]{1, 2, 3, 4});
        TranscribeResponse res = service.transcribe(userId, file, 5.0, "unknown", "codemix");

        assertEquals("ta-IN", res.detectedLanguage());
        assertEquals("Tamil", res.detectedLanguageName());
        assertEquals("தமிழ்", res.detectedLanguageNativeName());
        assertTrue(res.llmSupported());
        assertTrue(res.ttsSupported());

        assertThrows(ApiException.class, () ->
                service.transcribe(userId, file, 5.0, "xx-ZZ", "codemix"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "te-IN|Repu morning Java practice cheyali|en-IN",
            "hi-IN|Kal subah DSA revise karna hai|en-IN",
            "ta-IN|Naalai kaalai professor-ku leave email draft pannanum|en-IN",
            "kn-IN|Naale beligge OS notes revise maadabeku|en-IN",
            "ml-IN|Naale ravile project report prepare cheyyanam|en-IN",
            "bn-IN|Kaal shokale DBMS practice korte hobe|en-IN",
            "mr-IN|Udya sakali assignment complete karayche aahe|en-IN",
            "gu-IN|Aavtikale savare presentation draft karvanu che|en-IN",
            "en-IN|Tomorrow evening summarize my operating systems notes|te-IN"
    })
    void extractionPreservesDetectedLanguageAndHonorsIndependentResponseLanguage(
            String detectedLang,
            String inputText,
            String responseLang
    ) {
        SarvamAiClient client = mock(SarvamAiClient.class);
        AiUsageRepository usageRepo = mock(AiUsageRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        when(userRepo.getReferenceById(userId)).thenReturn(user);

        String mockedJson = """
                {
                  "detectedLanguage": "%s",
                  "tasks": [
                    {
                      "title": "Sample task",
                      "description": "Extracted task",
                      "deadline": null,
                      "preferredDate": "2026-12-26",
                      "preferredTimeWindow": "MORNING",
                      "priority": "MEDIUM",
                      "estimatedDurationMinutes": 45,
                      "durationEstimated": true,
                      "subtasks": ["Start first step"],
                      "executionType": "HUMAN_ONLY",
                      "actionType": "NONE",
                      "executionReason": "Requires user focus",
                      "requiresAdditionalInput": false,
                      "missingInformation": []
                    }
                  ],
                  "clarifications": []
                }
                """.formatted(detectedLang);

        ArgumentCaptor<String> sysPrompt = ArgumentCaptor.forClass(String.class);
        when(client.chatJsonCompletion(sysPrompt.capture(), eq(inputText), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", mockedJson, 120, 90));

        TaskExtractionServiceImpl service = new TaskExtractionServiceImpl(
                client, usageRepo, userRepo, new AiRateLimiter(props(), fixedClock), props(), registry, objectMapper, fixedClock, "Asia/Kolkata"
        );

        ExtractTasksResponse res = service.extractTasks(
                userId,
                "Asia/Kolkata",
                new ExtractTasksRequest(inputText, TaskSource.AI_TEXT, LocalDate.of(2026, 12, 25), "unknown", responseLang)
        );

        assertEquals(detectedLang, res.detectedLanguage());
        assertEquals(responseLang, res.responseLanguage());
        assertTrue(sysPrompt.getValue().contains(responseLang));
        assertEquals(1, res.tasks().size());
        assertNull(res.tasks().get(0).deadline());
    }

    @Test
    void emailDraftToolSupportsCrossLanguageTamilInputToEnglishOutput() {
        SarvamAiClient client = mock(SarvamAiClient.class);
        ArgumentCaptor<String> sysPrompt = ArgumentCaptor.forClass(String.class);
        when(client.chatJsonCompletion(sysPrompt.capture(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult(
                        "sarvam-105b",
                        """
                        {"subject":"Leave Request","body":"Dear Professor,\\n\\nI kindly request leave on [Date].","missingFacts":["Date"]}
                        """,
                        80, 50
                ));

        EmailDraftTool tool = new EmailDraftTool(client, objectMapper);
        ActionResult result = tool.execute(new ActionRequest(
                UUID.randomUUID(),
                null,
                ActionType.DRAFT_EMAIL,
                "Naalai professor-ku leave email ezhudanum",
                "en-IN",
                "Asia/Kolkata",
                Map.of("recipient", "Professor", "purpose", "Leave request", "language", "en-IN")
        ));

        assertTrue(sysPrompt.getValue().contains("en-IN"));
        assertEquals("Leave Request", result.outputContent().get("subject"));
        assertEquals(false, result.outputContent().get("sent"));
    }

    @Test
    void briefingTemplatesWorkForAll11BulbulLanguagesAndFallbackGracefullyForUrdu() {
        UserRepository userRepo = mock(UserRepository.class);
        TaskRepository taskRepo = mock(TaskRepository.class);
        ScheduleBlockRepository blockRepo = mock(ScheduleBlockRepository.class);
        BriefingCacheRepository cacheRepo = mock(BriefingCacheRepository.class);
        AiUsageRepository usageRepo = mock(AiUsageRepository.class);
        SarvamAiClient sarvamClient = mock(SarvamAiClient.class);

        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setName("Arjun Rao");
        user.setTimezone("Asia/Kolkata");
        user.setPreferredLanguage("en-IN");
        user.setWorkingHoursStart(LocalTime.of(9, 0));
        user.setWorkingHoursEnd(LocalTime.of(18, 0));

        Task t = new Task();
        t.setTitle("DBMS Revision");
        t.setPriority(TaskPriority.HIGH);
        t.setStatus(TaskStatus.TODO);

        when(userRepo.findById(userId)).thenReturn(Optional.of(user));
        when(taskRepo.findByUserIdAndStatusNot(userId, TaskStatus.COMPLETED)).thenReturn(List.of(t));
        when(blockRepo.findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(eq(userId), any(), any())).thenReturn(List.of());

        BriefingServiceImpl service = new BriefingServiceImpl(
                userRepo, taskRepo, blockRepo, cacheRepo, usageRepo, sarvamClient, props(), registry, fixedClock, "Asia/Kolkata"
        );

        for (LanguageCapability cap : registry.listTtsSupported()) {
            BriefingResponse resp = service.getWrittenBriefing(userId, new BriefingRequest(LocalDate.of(2026, 12, 25), cap.code()));
            assertEquals(cap.code(), resp.language());
            assertTrue(resp.ttsSupported(), "Expected TTS supported for " + cap.code());
            assertTrue(resp.scriptText().contains("Arjun"), "Expected greeting in " + cap.code());
        }

        // Unsupported TTS language (Urdu): MUST NOT call Bulbul TTS
        BriefingResponse urduAudio = service.getAudioBriefing(userId, new BriefingRequest(LocalDate.of(2026, 12, 25), "ur-IN"));
        assertFalse(urduAudio.ttsSupported());
        assertFalse(urduAudio.audioAvailable());
        assertEquals("hi-IN", urduAudio.fallbackSpokenLanguage());
        assertNotNull(urduAudio.fallbackMessage());
        verifyNoInteractions(sarvamClient);
    }
}
