package ai.taskpilot.subtask.dto;

import jakarta.validation.constraints.NotNull;

public record SubtaskStatusUpdateRequest(
        @NotNull(message = "completed flag is required")
        Boolean completed
) {
}
