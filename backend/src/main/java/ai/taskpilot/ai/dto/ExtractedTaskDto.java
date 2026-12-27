package ai.taskpilot.ai.dto;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionType;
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
        List<String> subtasks,
        ExecutionType executionType,
        ActionType actionType,
        String executionReason,
        boolean requiresAdditionalInput,
        List<String> missingInformation
) {
    public ExtractedTaskDto(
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
        this(title, description, deadline, preferredDate, preferredTimeWindow, priority,
                estimatedDurationMinutes, durationEstimated, subtasks,
                ExecutionType.HUMAN_ONLY, ActionType.NONE, null, false, List.of());
    }
}
