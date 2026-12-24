package ai.taskpilot.subtask.dto;

import java.util.UUID;

public record SubtaskResponse(
        UUID id,
        String title,
        boolean completed,
        int displayOrder
) {
}
