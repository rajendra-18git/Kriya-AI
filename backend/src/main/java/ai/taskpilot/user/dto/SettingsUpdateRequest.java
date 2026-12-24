package ai.taskpilot.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;

public record SettingsUpdateRequest(
        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 120)
        String name,

        @NotBlank(message = "Timezone is required")
        String timezone,

        @NotBlank(message = "Preferred language is required")
        String preferredLanguage,

        @NotNull(message = "Working hours start is required")
        LocalTime workingHoursStart,

        @NotNull(message = "Working hours end is required")
        LocalTime workingHoursEnd,

        @NotNull(message = "Break duration is required")
        @Min(value = 0, message = "Break duration must be at least 0 minutes")
        @Max(value = 60, message = "Break duration must not exceed 60 minutes")
        Integer breakMinutes
) {
}
