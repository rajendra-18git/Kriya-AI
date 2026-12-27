package ai.taskpilot.agent.entity;

public enum ExecutionStatus {
    PENDING,
    NEEDS_INPUT,
    RUNNING,
    AWAITING_APPROVAL,
    APPROVED,
    FAILED,
    CANCELLED
}
