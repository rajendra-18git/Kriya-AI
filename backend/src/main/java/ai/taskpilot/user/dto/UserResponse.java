package ai.taskpilot.user.dto;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String email,
        String timezone,
        String preferredLanguage,
        LocalTime workingHoursStart,
        LocalTime workingHoursEnd,
        Integer breakMinutes,
        Instant createdAt
) {
}
