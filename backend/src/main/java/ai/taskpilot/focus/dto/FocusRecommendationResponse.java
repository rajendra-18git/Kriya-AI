package ai.taskpilot.focus.dto;

import ai.taskpilot.task.entity.TaskPriority;
import java.time.Instant;
import java.util.UUID;

public record FocusRecommendationResponse(
        UUID taskId,
        String title,
        String description,
        TaskPriority priority,
        Instant deadline,
        int remainingDurationMinutes,
        String firstIncompleteSubtask,
        String reason
) {
}
