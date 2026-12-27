package ai.taskpilot.task.service;

import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.agent.entity.ExecutionType;
import ai.taskpilot.common.PageResponse;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.task.dto.BulkTaskCreateRequest;
import ai.taskpilot.task.dto.BulkTaskCreateResponse;
import ai.taskpilot.task.dto.TaskCreateRequest;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.dto.TaskStatusUpdateRequest;
import ai.taskpilot.task.dto.TaskUpdateRequest;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskSource;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.entity.TimeWindow;
import ai.taskpilot.task.mapper.TaskMapper;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.task.repository.TaskSpecifications;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskServiceImpl implements TaskService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt", "deadline", "preferredDate", "priority", "status", "title", "estimatedDurationMinutes"
    );

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskMapper taskMapper;
    private final Clock clock;
    private final String defaultTimezone;

    public TaskServiceImpl(
            TaskRepository taskRepository,
            UserRepository userRepository,
            TaskMapper taskMapper,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskMapper = taskMapper;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional
    public TaskResponse createTask(UUID userId, TaskCreateRequest request) {
        User user = getUser(userId);
        Task task = buildTaskEntity(user, request);
        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Override
    @Transactional
    public BulkTaskCreateResponse createTasksBulk(UUID userId, BulkTaskCreateRequest request) {
        User user = getUser(userId);
        List<Task> entities = request.tasks().stream()
                .map(req -> buildTaskEntity(user, req))
                .toList();
        List<TaskResponse> responses = taskRepository.saveAll(entities).stream()
                .map(taskMapper::toResponse)
                .toList();
        return new BulkTaskCreateResponse(responses.size(), responses);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> listTasks(
            UUID userId,
            String userTimezone,
            String view,
            TaskPriority priority,
            TaskStatus status,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String field = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, field));

        ZoneId zoneId = TimezoneUtils.parseOrDefault(userTimezone, defaultTimezone);
        Instant nowUtc = Instant.now(clock);
        LocalDate today = nowUtc.atZone(zoneId).toLocalDate();

        Page<Task> result = taskRepository.findAll(
                TaskSpecifications.filter(userId, view, priority, status, search, today, nowUtc),
                pageable
        );
        return PageResponse.from(result.map(taskMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public TaskResponse getTask(UUID userId, UUID taskId) {
        return taskMapper.toResponse(getOwnedTask(userId, taskId));
    }

    @Override
    @Transactional
    public TaskResponse updateTask(UUID userId, UUID taskId, TaskUpdateRequest request) {
        Task task = getOwnedTask(userId, taskId);
        task.setTitle(request.title().trim());
        task.setDescription(trimToNull(request.description()));
        if (request.priority() != null) {
            task.setPriority(request.priority());
            task.setPriorityAiEstimated(false);
        }
        task.setDeadline(request.deadline());
        task.setPreferredDate(request.preferredDate());
        if (request.preferredTimeWindow() != null) {
            task.setPreferredTimeWindow(request.preferredTimeWindow());
        }
        if (request.estimatedDurationMinutes() != null) {
            task.setEstimatedDurationMinutes(request.estimatedDurationMinutes());
            task.setDurationAiEstimated(false);
        }
        if (request.subtasks() != null) {
            task.replaceSubtasks(request.subtasks());
        }
        if (request.executionType() != null) {
            task.setExecutionType(request.executionType());
        }
        if (request.actionType() != null) {
            task.setActionType(request.actionType());
        }
        if (request.executionReason() != null) {
            task.setExecutionReason(trimToNull(request.executionReason()));
        }
        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Override
    @Transactional
    public void deleteTask(UUID userId, UUID taskId) {
        Task task = getOwnedTask(userId, taskId);
        taskRepository.delete(task);
    }

    @Override
    @Transactional
    public TaskResponse updateStatus(UUID userId, UUID taskId, TaskStatusUpdateRequest request) {
        Task task = getOwnedTask(userId, taskId);
        TaskStatus next = request.status();
        task.setStatus(next);
        if (next == TaskStatus.COMPLETED) {
            task.setCompletedAt(Instant.now(clock));
        } else {
            task.setCompletedAt(null);
        }
        return taskMapper.toResponse(taskRepository.save(task));
    }

    private Task buildTaskEntity(User user, TaskCreateRequest req) {
        Task task = new Task();
        task.setUser(user);
        task.setTitle(req.title().trim());
        task.setDescription(trimToNull(req.description()));
        task.setPriority(req.priority() != null ? req.priority() : TaskPriority.MEDIUM);
        task.setStatus(TaskStatus.TODO);
        task.setDeadline(req.deadline());
        task.setPreferredDate(req.preferredDate());
        task.setPreferredTimeWindow(req.preferredTimeWindow() != null ? req.preferredTimeWindow() : TimeWindow.ANY);
        task.setEstimatedDurationMinutes(req.estimatedDurationMinutes() != null ? req.estimatedDurationMinutes() : 30);
        task.setDurationAiEstimated(Boolean.TRUE.equals(req.durationEstimated()));
        task.setPriorityAiEstimated(Boolean.TRUE.equals(req.priorityEstimated()));
        task.setSource(req.source() != null ? req.source() : TaskSource.MANUAL);
        task.setExecutionType(req.executionType() != null ? req.executionType() : ExecutionType.HUMAN_ONLY);
        task.setActionType(req.actionType() != null ? req.actionType() : ActionType.NONE);
        task.setExecutionReason(trimToNull(req.executionReason()));
        task.replaceSubtasks(req.subtasks());
        return task;
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private Task getOwnedTask(UUID userId, UUID taskId) {
        return taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> ApiException.notFound("Task not found"));
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
