package ai.taskpilot.scheduler.dto;

import ai.taskpilot.task.entity.TaskPriority;
import java.util.UUID;

public record UnscheduledTaskDto(
        UUID taskId,
        String taskTitle,
        TaskPriority priority,
        int estimatedDurationMinutes,
        String reason
) {
}
