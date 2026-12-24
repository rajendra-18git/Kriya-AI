package ai.taskpilot.scheduler.dto;

import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.entity.TimeWindow;
import java.time.Instant;
import java.util.UUID;

public record ScheduleBlockResponse(
        UUID id,
        UUID taskId,
        String taskTitle,
        TaskPriority priority,
        TaskStatus taskStatus,
        TimeWindow preferredTimeWindow,
        int durationMinutes,
        Instant startTime,
        Instant endTime,
        ScheduleBlockStatus status,
        int version
) {
}
