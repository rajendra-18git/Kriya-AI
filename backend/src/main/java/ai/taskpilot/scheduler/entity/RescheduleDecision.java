package ai.taskpilot.scheduler.entity;

import ai.taskpilot.task.entity.Task;
import ai.taskpilot.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reschedule_decisions")
public class RescheduleDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private ScheduleBlock block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Column(nullable = false, length = 16)
    private String action;

    @Column(name = "previous_start", nullable = false)
    private Instant previousStart;

    @Column(name = "previous_end", nullable = false)
    private Instant previousEnd;

    @Column(name = "proposed_start")
    private Instant proposedStart;

    @Column(name = "proposed_end")
    private Instant proposedEnd;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public ScheduleBlock getBlock() { return block; }
    public void setBlock(ScheduleBlock block) { this.block = block; }
    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public Instant getPreviousStart() { return previousStart; }
    public void setPreviousStart(Instant previousStart) { this.previousStart = previousStart; }
    public Instant getPreviousEnd() { return previousEnd; }
    public void setPreviousEnd(Instant previousEnd) { this.previousEnd = previousEnd; }
    public Instant getProposedStart() { return proposedStart; }
    public void setProposedStart(Instant proposedStart) { this.proposedStart = proposedStart; }
    public Instant getProposedEnd() { return proposedEnd; }
    public void setProposedEnd(Instant proposedEnd) { this.proposedEnd = proposedEnd; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getCreatedAt() { return createdAt; }
}
