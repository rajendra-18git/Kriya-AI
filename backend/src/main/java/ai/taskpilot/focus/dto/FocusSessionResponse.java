package ai.taskpilot.focus.dto;

import ai.taskpilot.focus.entity.FocusSessionStatus;
import ai.taskpilot.task.entity.TaskPriority;
import java.time.Instant;
import java.util.UUID;

public record FocusSessionResponse(
        UUID id,
        UUID taskId,
        String taskTitle,
        TaskPriority priority,
        String firstIncompleteSubtask,
        int plannedDurationMinutes,
        int remainingTaskDurationMinutes,
        int actualFocusSeconds,
        FocusSessionStatus status,
        Instant startedAt,
        Instant lastResumedAt,
        Instant endedAt,
        Instant serverNow
) {
}
