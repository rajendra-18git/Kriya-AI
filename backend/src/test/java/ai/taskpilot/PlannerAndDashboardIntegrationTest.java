package ai.taskpilot;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.taskpilot.ai.client.SarvamAiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlannerAndDashboardIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private SarvamAiClient sarvamAiClient;

    private String registerToken() throws Exception {
        String email = "planner-" + System.nanoTime() + "@example.com";
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Priya\",\"email\":\"" + email + "\",\"password\":\"StrongPass123!\",\"timezone\":\"Asia/Kolkata\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void endToEndSettingsPlannerConfirmOverlapRejectionAndDashboardProgress() throws Exception {
        String token = registerToken();

        // Update scheduling settings
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Priya",
                                  "timezone": "Asia/Kolkata",
                                  "preferredLanguage": "te-IN",
                                  "workingHoursStart": "09:00:00",
                                  "workingHoursEnd": "17:00:00",
                                  "breakMinutes": 10
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("te-IN"))
                .andExpect(jsonPath("$.breakMinutes").value(10));

        LocalDate tomorrow = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);

        // Bulk save 2 tasks
        MvcResult bulkRes = mockMvc.perform(post("/api/tasks/bulk")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tasks": [
                                    {"title":"Java Practice","preferredDate":"%s","preferredTimeWindow":"MORNING","priority":"HIGH","estimatedDurationMinutes":45,"durationEstimated":true},
                                    {"title":"Project Review","preferredDate":"%s","preferredTimeWindow":"AFTERNOON","priority":"MEDIUM","estimatedDurationMinutes":60,"durationEstimated":true}
                                  ]
                                }
                                """.formatted(tomorrow, tomorrow)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdTasks = objectMapper.readTree(bulkRes.getResponse().getContentAsString()).get("tasks");
        String task1Id = createdTasks.get(0).get("id").asText();
        String task2Id = createdTasks.get(1).get("id").asText();

        // Generate unsaved proposal (zero AI calls!)
        MvcResult propRes = mockMvc.perform(post("/api/planner/generate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"" + tomorrow + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proposedBlocks.length()").value(2))
                .andExpect(jsonPath("$.totalPlannedMinutes").value(105))
                .andReturn();

        // Verify proposal is NOT persisted yet
        mockMvc.perform(get("/api/planner?date=" + tomorrow).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledBlocks.length()").value(0));

        // Reject overlapping confirm request -> 409 Conflict
        String start1 = objectMapper.readTree(propRes.getResponse().getContentAsString()).get("proposedBlocks").get(0).get("startTime").asText();
        String end1 = objectMapper.readTree(propRes.getResponse().getContentAsString()).get("proposedBlocks").get(0).get("endTime").asText();
        mockMvc.perform(post("/api/planner/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "%s",
                                  "blocks": [
                                    {"taskId":"%s","startTime":"%s","endTime":"%s"},
                                    {"taskId":"%s","startTime":"%s","endTime":"%s"}
                                  ]
                                }
                                """.formatted(tomorrow, task1Id, start1, end1, task2Id, start1, end1)))
                .andExpect(status().isConflict());

        // Confirm valid non-overlapping proposal
        JsonNode blocks = objectMapper.readTree(propRes.getResponse().getContentAsString()).get("proposedBlocks");
        String confirmPayload = """
                {
                  "date": "%s",
                  "blocks": [
                    {"taskId":"%s","startTime":"%s","endTime":"%s"},
                    {"taskId":"%s","startTime":"%s","endTime":"%s"}
                  ]
                }
                """.formatted(
                tomorrow,
                blocks.get(0).get("taskId").asText(), blocks.get(0).get("startTime").asText(), blocks.get(0).get("endTime").asText(),
                blocks.get(1).get("taskId").asText(), blocks.get(1).get("startTime").asText(), blocks.get(1).get("endTime").asText()
        );
        mockMvc.perform(post("/api/planner/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledBlocks.length()").value(2));

        // Verify dashboard returns real DB data
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unscheduledCount").value(0))
                .andExpect(jsonPath("$.suggestions").isArray());

        // Complete task 1 and verify status updates
        mockMvc.perform(patch("/api/tasks/" + task1Id + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
