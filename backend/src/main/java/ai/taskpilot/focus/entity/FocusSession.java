package ai.taskpilot.focus.entity;

import ai.taskpilot.task.entity.Task;
import ai.taskpilot.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "focus_sessions")
public class FocusSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Column(name = "planned_duration_minutes", nullable = false)
    private int plannedDurationMinutes;

    @Column(name = "actual_focus_seconds", nullable = false)
    private int actualFocusSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private FocusSessionStatus status = FocusSessionStatus.ACTIVE;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "last_resumed_at")
    private Instant lastResumedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }
    public int getPlannedDurationMinutes() { return plannedDurationMinutes; }
    public void setPlannedDurationMinutes(int plannedDurationMinutes) { this.plannedDurationMinutes = plannedDurationMinutes; }
    public int getActualFocusSeconds() { return actualFocusSeconds; }
    public void setActualFocusSeconds(int actualFocusSeconds) { this.actualFocusSeconds = actualFocusSeconds; }
    public FocusSessionStatus getStatus() { return status; }
    public void setStatus(FocusSessionStatus status) { this.status = status; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getLastResumedAt() { return lastResumedAt; }
    public void setLastResumedAt(Instant lastResumedAt) { this.lastResumedAt = lastResumedAt; }
    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }
}
