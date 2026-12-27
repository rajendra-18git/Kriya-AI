package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionType;
import java.util.List;

public record ClassifyTaskResponse(
        ExecutionType executionType,
        ActionType actionType,
        String executionReason,
        boolean toolImplemented,
        boolean requiresAdditionalInput,
        List<String> missingInformation
) {
}
