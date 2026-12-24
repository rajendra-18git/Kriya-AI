package ai.taskpilot.scheduler.dto;

import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TimeWindow;
import java.time.Instant;
import java.util.UUID;

public record ProposedBlockDto(
        UUID taskId,
        String taskTitle,
        TaskPriority priority,
        TimeWindow preferredTimeWindow,
        int durationMinutes,
        Instant startTime,
        Instant endTime,
        Instant deadline,
        boolean existing
) {
}
