package ai.taskpilot.scheduler.dto;

import ai.taskpilot.task.entity.TaskPriority;
import java.time.Instant;
import java.util.UUID;

public record RescheduleSuggestionDto(
        UUID blockId,
        UUID taskId,
        String taskTitle,
        TaskPriority priority,
        int remainingDurationMinutes,
        Instant previousStart,
        Instant previousEnd,
        Instant proposedStart,
        Instant proposedEnd,
        Instant deadline,
        boolean deadlineConflict,
        String deadlineWarning,
        String reason
) {
}
