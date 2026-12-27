package ai.taskpilot.task.mapper;

import ai.taskpilot.subtask.dto.SubtaskResponse;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class TaskMapper {

    private final Clock clock;

    public TaskMapper(Clock clock) {
        this.clock = clock;
    }

    public TaskResponse toResponse(Task task) {
        Instant now = Instant.now(clock);
        boolean overdue = isOverdue(task, now);
        List<SubtaskResponse> subtasks = task.getSubtasks().stream()
                .map(s -> new SubtaskResponse(s.getId(), s.getTitle(), s.isCompleted(), s.getDisplayOrder()))
                .toList();

        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getPriority(),
                task.getStatus(),
                task.getDeadline(),
                task.getPreferredDate(),
                task.getPreferredTimeWindow(),
                task.getEstimatedDurationMinutes(),
                task.isDurationAiEstimated(),
                task.isPriorityAiEstimated(),
                task.getSource(),
                task.getExecutionType(),
                task.getActionType(),
                task.getExecutionReason(),
                overdue,
                task.getCompletedAt(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                subtasks
        );
    }

    public boolean isOverdue(Task task, Instant now) {
        return task.getDeadline() != null
                && task.getStatus() != TaskStatus.COMPLETED
                && task.getDeadline().isBefore(now);
    }
}
