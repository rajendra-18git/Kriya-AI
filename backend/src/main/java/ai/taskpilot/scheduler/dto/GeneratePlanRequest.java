package ai.taskpilot.scheduler.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record GeneratePlanRequest(
        @NotNull(message = "Planning date is required")
        LocalDate date,
        List<UUID> includeTaskIds,
        Boolean replaceExisting
) {
}
