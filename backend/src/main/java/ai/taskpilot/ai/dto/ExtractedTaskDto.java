package ai.taskpilot.ai.dto;

import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TimeWindow;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ExtractedTaskDto(
        String title,
        String description,
        Instant deadline,
        LocalDate preferredDate,
        TimeWindow preferredTimeWindow,
        TaskPriority priority,
        int estimatedDurationMinutes,
        boolean durationEstimated,
        List<String> subtasks
) {
}
