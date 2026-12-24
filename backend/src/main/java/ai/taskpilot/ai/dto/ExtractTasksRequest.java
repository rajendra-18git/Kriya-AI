package ai.taskpilot.ai.dto;

import ai.taskpilot.task.entity.TaskSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ExtractTasksRequest(
        @NotBlank(message = "Input text is required")
        @Size(max = 2000, message = "Input text must not exceed 2000 characters")
        String text,

        TaskSource source,

        LocalDate referenceDate
) {
}
