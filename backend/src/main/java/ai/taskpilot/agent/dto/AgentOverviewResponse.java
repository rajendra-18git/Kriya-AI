package ai.taskpilot.agent.dto;

public record AgentOverviewResponse(
        long awaitingApproval,
        long approved,
        long needsInput,
        long failed,
        long running,
        long total
) {
}
