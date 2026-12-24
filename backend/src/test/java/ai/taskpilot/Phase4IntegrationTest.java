package ai.taskpilot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamSttResult;
import ai.taskpilot.ai.dto.SarvamTtsResult;
import ai.taskpilot.exception.SarvamException;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4IntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private ScheduleBlockRepository blockRepository;

    @MockitoBean private SarvamAiClient sarvamAiClient;

    private String[] registerUser(String name) throws Exception {
        String email = "p4-" + System.nanoTime() + "@example.com";
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"StrongPass123!","timezone":"Asia/Kolkata","preferredLanguage":"en-IN"}
                                """.formatted(name, email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return new String[]{json.get("accessToken").asText(), json.get("user").get("id").asText()};
    }

    @Test
    void speechToTextValidatesInputRecordsUsageAndHandlesErrors() throws Exception {
        String[] auth = registerUser("Kiran");
        String token = auth[0];

        when(sarvamAiClient.transcribeAudio(any(), anyString(), anyString(), anyString()))
                .thenReturn(new SarvamSttResult("saaras:v4", "Repu morning Java practice cheyali", "te-IN"));

        MockMultipartFile validAudio = new MockMultipartFile(
                "file", "note.webm", "audio/webm", new byte[]{1, 2, 3, 4, 5});

        mockMvc.perform(multipart("/api/ai/transcribe")
                        .file(validAudio)
                        .param("durationSeconds", "8.5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transcript").value("Repu morning Java practice cheyali"))
                .andExpect(jsonPath("$.model").value("saaras:v4"));

        // Usage summary records STT call and flags cost as estimate
        mockMvc.perform(get("/api/ai/usage").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sttRequests").value(1))
                .andExpect(jsonPath("$.costIsEstimate").value(true));

        // Empty audio rejected
        MockMultipartFile emptyAudio = new MockMultipartFile("file", "empty.webm", "audio/webm", new byte[]{});
        mockMvc.perform(multipart("/api/ai/transcribe")
                        .file(emptyAudio)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Empty transcript rejected as 422
        when(sarvamAiClient.transcribeAudio(any(), anyString(), anyString(), anyString()))
                .thenReturn(new SarvamSttResult("saaras:v4", "   ", "unknown"));
        mockMvc.perform(multipart("/api/ai/transcribe")
                        .file(validAudio)
                        .param("durationSeconds", "4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void focusSessionNeverAutoCompletesUnfinishedTasks() throws Exception {
        String[] auth = registerUser("Sita");
        String token = auth[0];

        MvcResult created = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Study algorithms\",\"priority\":\"HIGH\",\"estimatedDurationMinutes\":45,\"subtasks\":[\"Read graph BFS\"]}"))
                .andExpect(status().isCreated())
                .andReturn();
        String taskId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        // Recommendation picks the task + first incomplete subtask
        mockMvc.perform(get("/api/focus/recommendation").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.firstIncompleteSubtask").value("Read graph BFS"));

        // Start, pause, resume, finish WITHOUT completing task
        MvcResult started = mockMvc.perform(post("/api/focus/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskId\":\"" + taskId + "\",\"plannedDurationMinutes\":25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        String sessionId = objectMapper.readTree(started.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/focus/" + sessionId + "/pause").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(post("/api/focus/" + sessionId + "/resume").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/focus/" + sessionId + "/finish")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"markTaskCompleted\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Verify task is NOT marked COMPLETED
        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void smartReschedulingSuggestsAndRequiresExplicitUserAction() throws Exception {
        String[] authA = registerUser("Arjun");
        String[] authB = registerUser("Meera");
        String tokenA = authA[0];
        String tokenB = authB[0];
        UUID userAId = UUID.fromString(authA[1]);

        MvcResult taskRes = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Write report\",\"priority\":\"HIGH\",\"estimatedDurationMinutes\":30}"))
                .andExpect(status().isCreated())
                .andReturn();
        UUID taskId = UUID.fromString(objectMapper.readTree(taskRes.getResponse().getContentAsString()).get("id").asText());

        // Seed an elapsed unfinished block directly
        User userA = userRepository.findById(userAId).orElseThrow();
        Task task = taskRepository.findById(taskId).orElseThrow();
        ScheduleBlock elapsed = new ScheduleBlock();
        elapsed.setUser(userA);
        elapsed.setTask(task);
        elapsed.setStartTime(Instant.now().minus(3, ChronoUnit.HOURS));
        elapsed.setEndTime(Instant.now().minus(2, ChronoUnit.HOURS));
        elapsed.setStatus(ScheduleBlockStatus.PLANNED);
        elapsed = blockRepository.save(elapsed);

        MvcResult sugRes = mockMvc.perform(get("/api/planner/reschedule-suggestions")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].blockId").value(elapsed.getId().toString()))
                .andReturn();

        // Cross-user isolation: Meera cannot reject Arjun's block
        mockMvc.perform(post("/api/planner/reschedule")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":\"" + elapsed.getId() + "\",\"action\":\"REJECT\"}"))
                .andExpect(status().isNotFound());

        // Reject hides suggestion from future queries without modifying block times
        mockMvc.perform(post("/api/planner/reschedule")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":\"" + elapsed.getId() + "\",\"action\":\"REJECT\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/planner/reschedule-suggestions")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Verify proposal was present before reject
        assert sugRes.getResponse().getContentAsString().contains("Write report");
    }

    @Test
    void briefingCachesUnchangedAudioAndFallsBackGracefullyToText() throws Exception {
        String[] auth = registerUser("Lakshmi");
        String token = auth[0];

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Prepare demo\",\"priority\":\"URGENT\",\"estimatedDurationMinutes\":45}"))
                .andExpect(status().isCreated());

        // Telugu written briefing (free)
        mockMvc.perform(post("/api/briefing/text")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"te-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("te-IN"))
                .andExpect(jsonPath("$.audioAvailable").value(false));

        // First audio request invokes Sarvam TTS once
        when(sarvamAiClient.synthesizeSpeech(anyString(), anyString(), anyString()))
                .thenReturn(new SarvamTtsResult("bulbul:v4-flash", "req-1", new byte[]{82, 73, 70, 70}));

        mockMvc.perform(post("/api/briefing/audio")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.audioAvailable").value(true));

        // Second identical request returns cached audio (no extra Sarvam TTS call!)
        mockMvc.perform(post("/api/briefing/audio")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"en-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(true))
                .andExpect(jsonPath("$.audioAvailable").value(true));

        verify(sarvamAiClient, times(1)).synthesizeSpeech(anyString(), anyString(), anyString());

        // When TTS fails for te-IN, written fallback is still returned
        when(sarvamAiClient.synthesizeSpeech(anyString(), anyString(), anyString()))
                .thenThrow(new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, "SARVAM_CREDITS_EXHAUSTED", "Credits exhausted"));

        mockMvc.perform(post("/api/briefing/audio")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"te-IN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.audioAvailable").value(false))
                .andExpect(jsonPath("$.fallbackMessage").value("Credits exhausted"));
    }
}
