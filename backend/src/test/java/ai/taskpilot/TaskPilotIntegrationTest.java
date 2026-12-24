package ai.taskpilot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.exception.SarvamException;
import ai.taskpilot.task.repository.TaskRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskPilotIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TaskRepository taskRepository;

    @MockitoBean private SarvamAiClient sarvamAiClient;

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        String body = """
                {"name":"%s","email":"%s","password":"%s","timezone":"Asia/Kolkata","preferredLanguage":"en-IN"}
                """.formatted(name, email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void authLifecycleAndUnauthorizedProtection() throws Exception {
        mockMvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());

        String email = "auth-" + System.nanoTime() + "@example.com";
        String token = registerAndGetToken("Kandi", email, "StrongPass123!");

        // Duplicate email -> 409
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kandi2\",\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isConflict());

        // Login success
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        // Login wrong password -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass999!\"}"))
                .andExpect(status().isUnauthorized());

        // /me
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void taskCrudBulkSubtaskOverdueAndCrossUserIsolation() throws Exception {
        String tokenA = registerAndGetToken("Alice", "alice-" + System.nanoTime() + "@example.com", "StrongPass123!");
        String tokenB = registerAndGetToken("Bob", "bob-" + System.nanoTime() + "@example.com", "StrongPass123!");

        String pastDeadline = Instant.now().minus(2, ChronoUnit.HOURS).toString();
        String createBody = """
                {
                  "title": "Submit hackathon slides",
                  "description": "Prepare final deck",
                  "priority": "URGENT",
                  "deadline": "%s",
                  "preferredDate": "2026-12-25",
                  "preferredTimeWindow": "EVENING",
                  "estimatedDurationMinutes": 60,
                  "subtasks": ["Draft slides", "Review timing"]
                }
                """.formatted(pastDeadline);

        MvcResult createdRes = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(true))
                .andExpect(jsonPath("$.priority").value("URGENT"))
                .andExpect(jsonPath("$.subtasks.length()").value(2))
                .andReturn();

        JsonNode created = objectMapper.readTree(createdRes.getResponse().getContentAsString());
        String taskId = created.get("id").asText();
        String subtaskId = created.get("subtasks").get(0).get("id").asText();

        // Cross-user isolation: Bob cannot read, update, toggle subtask, or delete Alice's task
        mockMvc.perform(get("/api/tasks/" + taskId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hacked\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/subtasks/" + subtaskId + "/status")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/" + taskId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Alice toggles subtask
        mockMvc.perform(patch("/api/subtasks/" + subtaskId + "/status")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        // Alice completes task -> no longer overdue
        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        // Bulk task creation
        String bulkBody = """
                {
                  "tasks": [
                    {"title":"Practice Java","preferredDate":"2026-12-26","preferredTimeWindow":"MORNING","priority":"MEDIUM","estimatedDurationMinutes":45,"durationEstimated":true,"source":"AI_TEXT"},
                    {"title":"Complete project","preferredDate":"2026-12-26","preferredTimeWindow":"EVENING","priority":"HIGH","estimatedDurationMinutes":90,"durationEstimated":true,"source":"AI_TEXT"}
                  ]
                }
                """;
        mockMvc.perform(post("/api/tasks/bulk")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bulkBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdCount").value(2));

        // Search & filter
        mockMvc.perform(get("/api/tasks?search=java&priority=MEDIUM")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Delete
        mockMvc.perform(delete("/api/tasks/" + taskId).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
    }

    @Test
    void extractTasksReturnsPreviewOnlyAndManualFallbackWorksWhenSarvamDown() throws Exception {
        String token = registerAndGetToken("Charan", "charan-" + System.nanoTime() + "@example.com", "StrongPass123!");
        long beforeCount = taskRepository.count();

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
                      "subtasks": ["Revise concepts"]
                    }
                  ],
                  "clarifications": []
                }
                """;
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenReturn(new SarvamChatResult("sarvam-105b", aiJson, 200, 100));

        mockMvc.perform(post("/api/ai/extract-tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Repu morning Java practice cheyali\",\"source\":\"AI_TEXT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks[0].title").value("Practice Java"))
                .andExpect(jsonPath("$.tasks[0].deadline").doesNotExist());

        // Preview only — must NOT persist!
        assertThat(taskRepository.count()).isEqualTo(beforeCount);

        // When Sarvam is down, extraction returns 503 while manual task creation still succeeds!
        when(sarvamAiClient.chatJsonCompletion(anyString(), anyString(), anyMap()))
                .thenThrow(new SarvamException(HttpStatus.SERVICE_UNAVAILABLE, "SARVAM_NOT_CONFIGURED", "Not configured"));

        mockMvc.perform(post("/api/ai/extract-tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Evening gym\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("SARVAM_NOT_CONFIGURED"));

        mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Manual task works\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Manual task works"));
    }
}
