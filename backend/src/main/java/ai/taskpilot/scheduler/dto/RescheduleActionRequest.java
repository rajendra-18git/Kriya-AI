package ai.taskpilot.scheduler.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record RescheduleActionRequest(
        @NotNull(message = "blockId is required")
        UUID blockId,

        @NotBlank(message = "action is required (ACCEPT, EDIT, or REJECT)")
        String action,

        Instant newStartTime,

        Instant newEndTime,

        String reason
) {
}
