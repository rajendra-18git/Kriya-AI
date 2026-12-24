package ai.taskpilot.task.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BulkTaskCreateRequest(
        @NotEmpty(message = "At least one task is required")
        @Size(max = 20, message = "Cannot create more than 20 tasks in a single request")
        List<@Valid TaskCreateRequest> tasks
) {
}
