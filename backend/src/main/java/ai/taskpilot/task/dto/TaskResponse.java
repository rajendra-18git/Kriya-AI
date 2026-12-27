package ai.taskpilot.task.dto;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionType;
import ai.taskpilot.subtask.dto.SubtaskResponse;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskSource;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.entity.TimeWindow;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        TaskPriority priority,
        TaskStatus status,
        Instant deadline,
        LocalDate preferredDate,
        TimeWindow preferredTimeWindow,
        int estimatedDurationMinutes,
        boolean durationAiEstimated,
        boolean priorityAiEstimated,
        TaskSource source,
        ExecutionType executionType,
        ActionType actionType,
        String executionReason,
        boolean overdue,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt,
        List<SubtaskResponse> subtasks
) {
}
