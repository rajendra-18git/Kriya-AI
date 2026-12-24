package ai.taskpilot.scheduler.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record ConfirmBlockItem(
        @NotNull(message = "taskId is required")
        UUID taskId,
        @NotNull(message = "startTime is required")
        Instant startTime,
        @NotNull(message = "endTime is required")
        Instant endTime
) {
}
