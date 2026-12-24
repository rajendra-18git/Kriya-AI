package ai.taskpilot.focus.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record StartFocusRequest(
        @NotNull(message = "taskId is required")
        UUID taskId,

        @Min(value = 1, message = "Focus duration must be at least 1 minute")
        @Max(value = 240, message = "Focus duration cannot exceed 240 minutes")
        int plannedDurationMinutes
) {
}
