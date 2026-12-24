package ai.taskpilot.ai.dto;

import java.util.List;

public record ExtractTasksResponse(
        List<ExtractedTaskDto> tasks,
        List<String> clarifications
) {
}
