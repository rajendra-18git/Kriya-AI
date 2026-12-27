package ai.taskpilot.task.entity;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionType;
import ai.taskpilot.subtask.entity.Subtask;
import ai.taskpilot.user.entity.User;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TaskStatus status = TaskStatus.TODO;

    @Column
    private Instant deadline;

    @Column(name = "preferred_date")
    private LocalDate preferredDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_time_window", nullable = false, length = 16)
    private TimeWindow preferredTimeWindow = TimeWindow.ANY;

    @Column(name = "estimated_duration_minutes", nullable = false)
    private Integer estimatedDurationMinutes = 30;

    @Column(name = "remaining_duration_minutes")
    private Integer remainingDurationMinutes;

    @Column(name = "duration_ai_estimated", nullable = false)
    private boolean durationAiEstimated = false;

    @Column(name = "priority_ai_estimated", nullable = false)
    private boolean priorityAiEstimated = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TaskSource source = TaskSource.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_type", nullable = false, length = 24)
    private ExecutionType executionType = ExecutionType.HUMAN_ONLY;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 32)
    private ActionType actionType = ActionType.NONE;

    @Column(name = "execution_reason", length = 500)
    private String executionReason;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC")
    private List<Subtask> subtasks = new ArrayList<>();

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

    public void addSubtask(Subtask subtask) {
        subtask.setTask(this);
        this.subtasks.add(subtask);
    }

    public void replaceSubtasks(List<String> titles) {
        this.subtasks.clear();
        if (titles == null) {
            return;
        }
        int order = 0;
        for (String title : titles) {
            if (title != null && !title.isBlank()) {
                Subtask s = new Subtask();
                s.setTitle(title.trim());
                s.setCompleted(false);
                s.setDisplayOrder(order++);
                addSubtask(s);
            }
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }

    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }

    public Instant getDeadline() { return deadline; }
    public void setDeadline(Instant deadline) { this.deadline = deadline; }

    public LocalDate getPreferredDate() { return preferredDate; }
    public void setPreferredDate(LocalDate preferredDate) { this.preferredDate = preferredDate; }

    public TimeWindow getPreferredTimeWindow() { return preferredTimeWindow; }
    public void setPreferredTimeWindow(TimeWindow preferredTimeWindow) { this.preferredTimeWindow = preferredTimeWindow; }

    public Integer getEstimatedDurationMinutes() { return estimatedDurationMinutes; }
    public void setEstimatedDurationMinutes(Integer estimatedDurationMinutes) {
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        if (this.remainingDurationMinutes == null) {
            this.remainingDurationMinutes = estimatedDurationMinutes;
        }
    }

    public Integer getRemainingDurationMinutes() {
        return remainingDurationMinutes != null ? remainingDurationMinutes : estimatedDurationMinutes;
    }
    public void setRemainingDurationMinutes(Integer remainingDurationMinutes) {
        this.remainingDurationMinutes = remainingDurationMinutes;
    }

    public boolean isDurationAiEstimated() { return durationAiEstimated; }
    public void setDurationAiEstimated(boolean durationAiEstimated) { this.durationAiEstimated = durationAiEstimated; }

    public boolean isPriorityAiEstimated() { return priorityAiEstimated; }
    public void setPriorityAiEstimated(boolean priorityAiEstimated) { this.priorityAiEstimated = priorityAiEstimated; }

    public TaskSource getSource() { return source; }
    public void setSource(TaskSource source) { this.source = source; }

    public ExecutionType getExecutionType() { return executionType != null ? executionType : ExecutionType.HUMAN_ONLY; }
    public void setExecutionType(ExecutionType executionType) { this.executionType = executionType != null ? executionType : ExecutionType.HUMAN_ONLY; }

    public ActionType getActionType() { return actionType != null ? actionType : ActionType.NONE; }
    public void setActionType(ActionType actionType) { this.actionType = actionType != null ? actionType : ActionType.NONE; }

    public String getExecutionReason() { return executionReason; }
    public void setExecutionReason(String executionReason) { this.executionReason = executionReason; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public List<Subtask> getSubtasks() { return subtasks; }
}
