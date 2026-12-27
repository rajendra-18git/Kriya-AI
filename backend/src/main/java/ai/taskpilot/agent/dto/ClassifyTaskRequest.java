package ai.taskpilot.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ClassifyTaskRequest(
        UUID taskId,
        @NotBlank(message = "Text is required for classification")
        @Size(max = 2000, message = "Text must not exceed 2000 characters")
        String text,
        String preferredLanguage
) {
}
