package ai.taskpilot.scheduler.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record ConfirmPlanRequest(
        @NotNull(message = "Planning date is required")
        LocalDate date,
        @NotNull(message = "Blocks list is required")
        List<@Valid ConfirmBlockItem> blocks,
        Boolean replaceExisting
) {
}
