package ai.taskpilot.focus.service;

import ai.taskpilot.exception.ApiException;
import ai.taskpilot.focus.dto.FinishFocusRequest;
import ai.taskpilot.focus.dto.FocusRecommendationResponse;
import ai.taskpilot.focus.dto.FocusSessionResponse;
import ai.taskpilot.focus.dto.StartFocusRequest;
import ai.taskpilot.focus.entity.FocusSession;
import ai.taskpilot.focus.entity.FocusSessionStatus;
import ai.taskpilot.focus.repository.FocusSessionRepository;
import ai.taskpilot.subtask.entity.Subtask;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FocusServiceImpl implements FocusService {

    private final FocusSessionRepository sessionRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public FocusServiceImpl(
            FocusSessionRepository sessionRepository,
            TaskRepository taskRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.sessionRepository = sessionRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FocusRecommendationResponse> recommend(UUID userId) {
        List<Task> pending = taskRepository.findByUserIdAndStatusNot(userId, TaskStatus.COMPLETED);
        return pending.stream()
                .min(Comparator
                        .comparing((Task t) -> t.getDeadline() == null ? 1 : 0)
                        .thenComparing(t -> t.getDeadline() != null ? t.getDeadline() : Instant.MAX)
                        .thenComparingInt(t -> -priorityWeight(t.getPriority()))
                        .thenComparingInt(Task::getRemainingDurationMinutes))
                .map(task -> {
                    String reason = task.getDeadline() != null
                            ? "Closest approaching deadline with " + task.getPriority() + " priority."
                            : "Highest priority unfinished task with shortest remaining duration.";
                    return new FocusRecommendationResponse(
                            task.getId(),
                            task.getTitle(),
                            task.getDescription(),
                            task.getPriority(),
                            task.getDeadline(),
                            Math.max(5, task.getRemainingDurationMinutes()),
                            firstIncompleteSubtask(task),
                            reason
                    );
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FocusSessionResponse> getActiveSession(UUID userId) {
        return sessionRepository.findFirstByUserIdAndStatusInOrderByStartedAtDesc(
                        userId, List.of(FocusSessionStatus.ACTIVE, FocusSessionStatus.PAUSED))
                .map(this::toResponse);
    }

    @Override
    @Transactional
    public FocusSessionResponse start(UUID userId, StartFocusRequest request) {
        // Avoid duplicate active sessions for the same user
        Optional<FocusSession> existing = sessionRepository.findFirstByUserIdAndStatusInOrderByStartedAtDesc(
                userId, List.of(FocusSessionStatus.ACTIVE, FocusSessionStatus.PAUSED));
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        Task task = taskRepository.findByIdAndUserId(request.taskId(), userId)
                .orElseThrow(() -> ApiException.notFound("Task not found"));
        if (task.getStatus() == TaskStatus.COMPLETED) {
            throw ApiException.badRequest("Cannot start focus session on a completed task");
        }

        Instant now = Instant.now(clock);
        task.setStatus(TaskStatus.IN_PROGRESS);
        taskRepository.save(task);

        FocusSession session = new FocusSession();
        session.setUser(user);
        session.setTask(task);
        session.setPlannedDurationMinutes(request.plannedDurationMinutes());
        session.setActualFocusSeconds(0);
        session.setStatus(FocusSessionStatus.ACTIVE);
        session.setStartedAt(now);
        session.setLastResumedAt(now);
        return toResponse(sessionRepository.save(session));
    }

    @Override
    @Transactional
    public FocusSessionResponse pause(UUID userId, UUID sessionId) {
        FocusSession session = getOwnedSession(userId, sessionId);
        if (session.getStatus() == FocusSessionStatus.ACTIVE) {
            Instant now = Instant.now(clock);
            int delta = elapsedSince(session.getLastResumedAt(), now);
            session.setActualFocusSeconds(session.getActualFocusSeconds() + delta);
            session.setLastResumedAt(null);
            session.setStatus(FocusSessionStatus.PAUSED);
            session = sessionRepository.save(session);
        }
        return toResponse(session);
    }

    @Override
    @Transactional
    public FocusSessionResponse resume(UUID userId, UUID sessionId) {
        FocusSession session = getOwnedSession(userId, sessionId);
        if (session.getStatus() == FocusSessionStatus.PAUSED) {
            session.setLastResumedAt(Instant.now(clock));
            session.setStatus(FocusSessionStatus.ACTIVE);
            session = sessionRepository.save(session);
        }
        return toResponse(session);
    }

    @Override
    @Transactional
    public FocusSessionResponse finish(UUID userId, UUID sessionId, FinishFocusRequest request) {
        FocusSession session = getOwnedSession(userId, sessionId);
        if (session.getStatus() == FocusSessionStatus.COMPLETED) {
            return toResponse(session);
        }

        Instant now = Instant.now(clock);
        if (session.getStatus() == FocusSessionStatus.ACTIVE) {
            session.setActualFocusSeconds(session.getActualFocusSeconds() + elapsedSince(session.getLastResumedAt(), now));
        }
        session.setLastResumedAt(null);
        session.setEndedAt(now);
        session.setStatus(FocusSessionStatus.COMPLETED);

        Task task = session.getTask();
        int focusedMinutes = Math.max(0, session.getActualFocusSeconds() / 60);
        int updatedRemaining = Math.max(0, task.getRemainingDurationMinutes() - focusedMinutes);
        task.setRemainingDurationMinutes(updatedRemaining);

        // NEVER auto-complete unfinished tasks unless the user explicitly confirmed completion
        if (request != null && request.markTaskCompleted()) {
            task.setStatus(TaskStatus.COMPLETED);
            task.setCompletedAt(now);
            task.setRemainingDurationMinutes(0);
        }
        taskRepository.save(task);
        return toResponse(sessionRepository.save(session));
    }

    private FocusSession getOwnedSession(UUID userId, UUID sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("Focus session not found"));
    }

    private int elapsedSince(Instant start, Instant now) {
        if (start == null || now.isBefore(start)) return 0;
        return (int) Math.min(Integer.MAX_VALUE, Duration.between(start, now).toSeconds());
    }

    private String firstIncompleteSubtask(Task task) {
        return task.getSubtasks().stream()
                .filter(s -> !s.isCompleted())
                .map(Subtask::getTitle)
                .findFirst()
                .orElse(null);
    }

    private int priorityWeight(TaskPriority priority) {
        if (priority == null) return 2;
        return switch (priority) {
            case URGENT -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private FocusSessionResponse toResponse(FocusSession s) {
        Task t = s.getTask();
        Instant now = Instant.now(clock);
        int liveSeconds = s.getActualFocusSeconds()
                + (s.getStatus() == FocusSessionStatus.ACTIVE ? elapsedSince(s.getLastResumedAt(), now) : 0);
        return new FocusSessionResponse(
                s.getId(),
                t.getId(),
                t.getTitle(),
                t.getPriority(),
                firstIncompleteSubtask(t),
                s.getPlannedDurationMinutes(),
                t.getRemainingDurationMinutes(),
                liveSeconds,
                s.getStatus(),
                s.getStartedAt(),
                s.getLastResumedAt(),
                s.getEndedAt(),
                now
        );
    }
}
