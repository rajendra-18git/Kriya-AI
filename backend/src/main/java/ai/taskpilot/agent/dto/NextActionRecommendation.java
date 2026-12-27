package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import java.util.UUID;

public record NextActionRecommendation(
        String recommendationType,
        String title,
        String reason,
        ActionType actionType,
        UUID taskId,
        UUID executionId,
        Integer estimatedDurationMinutes,
        String ctaLabel,
        String targetRoute
) {
}
