package ai.taskpilot.task.dto;

import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskSource;
import ai.taskpilot.task.entity.TimeWindow;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TaskCreateRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must not exceed 200 characters")
        String title,

        @Size(max = 4000, message = "Description must not exceed 4000 characters")
        String description,

        TaskPriority priority,

        Instant deadline,

        LocalDate preferredDate,

        TimeWindow preferredTimeWindow,

        @Min(value = 5, message = "Estimated duration must be at least 5 minutes")
        @Max(value = 480, message = "Estimated duration must not exceed 480 minutes")
        Integer estimatedDurationMinutes,

        Boolean durationEstimated,

        Boolean priorityEstimated,

        TaskSource source,

        @Size(max = 20, message = "Maximum 20 subtasks allowed per task")
        List<@NotBlank @Size(max = 200) String> subtasks
) {
}
