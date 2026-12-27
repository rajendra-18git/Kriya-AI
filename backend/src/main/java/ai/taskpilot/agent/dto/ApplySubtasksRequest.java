package ai.taskpilot.agent.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ApplySubtasksRequest(
        UUID taskId,

        @NotEmpty(message = "At least one subtask title is required")
        @Size(max = 20, message = "Cannot apply more than 20 subtasks at once")
        List<String> subtaskTitles,

        Boolean replaceExisting
) {
}
