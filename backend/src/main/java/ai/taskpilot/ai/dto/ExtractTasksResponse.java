package ai.taskpilot.ai.dto;

import java.util.List;

public record ExtractTasksResponse(
        List<ExtractedTaskDto> tasks,
        List<String> clarifications,
        String inputLanguage,
        String detectedLanguage,
        String responseLanguage
) {
    public ExtractTasksResponse(List<ExtractedTaskDto> tasks, List<String> clarifications) {
        this(tasks, clarifications, "unknown", "unknown", "en-IN");
    }
}
