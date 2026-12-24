package ai.taskpilot.task.dto;

import java.util.List;

public record BulkTaskCreateResponse(
        int createdCount,
        List<TaskResponse> tasks
) {
}
