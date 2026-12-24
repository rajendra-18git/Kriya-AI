package ai.taskpilot.briefing.dto;

import java.time.LocalDate;

public record BriefingRequest(
        LocalDate date,
        String language
) {
}
