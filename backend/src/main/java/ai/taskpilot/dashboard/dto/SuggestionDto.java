package ai.taskpilot.dashboard.dto;

import java.util.UUID;

public record SuggestionDto(
        String type,
        String title,
        String description,
        UUID taskId
) {
}
