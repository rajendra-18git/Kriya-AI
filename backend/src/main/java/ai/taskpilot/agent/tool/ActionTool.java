package ai.taskpilot.agent.tool;

import ai.taskpilot.agent.dto.ActionRequest;
import ai.taskpilot.agent.dto.ActionResult;
import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.entity.ActionType;
import java.util.List;
import java.util.Map;

public interface ActionTool {

    ActionType getActionType();

    ToolDefinitionResponse getToolDefinition();

    /**
     * Validates required input parameters before invoking any AI model.
     * Returns a list of missing field descriptions (empty when ready to execute).
     */
    List<String> findMissingFields(String requestText, Map<String, Object> parameters);

    /**
     * Executes the action and returns a structured, validated result.
     */
    ActionResult execute(ActionRequest request);

    /**
     * Formats the stored output map as downloadable bytes with a filename and content type.
     */
    default DownloadPayload formatForDownload(Map<String, Object> outputContent, String baseId) {
        String markdown = outputContent != null && outputContent.get("markdown") != null
                ? String.valueOf(outputContent.get("markdown"))
                : "";
        return new DownloadPayload(
                "kriya-" + getActionType().name().toLowerCase() + "-" + baseId.substring(0, Math.min(8, baseId.length())) + ".md",
                "text/markdown; charset=UTF-8",
                markdown.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
    }

    record DownloadPayload(String filename, String contentType, byte[] bytes) {
    }
}
