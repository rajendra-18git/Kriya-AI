package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AgentExecutionResponse(
        UUID id,
        UUID taskId,
        String taskTitle,
        ActionType actionType,
        ExecutionStatus status,
        String requestText,
        Map<String, Object> inputParameters,
        Map<String, Object> outputContent,
        List<String> missingFields,
        String errorMessage,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        Instant approvedAt,
        Integer version
) {
}
