package ai.taskpilot.task.service;

import ai.taskpilot.common.PageResponse;
import ai.taskpilot.task.dto.BulkTaskCreateRequest;
import ai.taskpilot.task.dto.BulkTaskCreateResponse;
import ai.taskpilot.task.dto.TaskCreateRequest;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.dto.TaskStatusUpdateRequest;
import ai.taskpilot.task.dto.TaskUpdateRequest;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import java.util.UUID;

public interface TaskService {
    TaskResponse createTask(UUID userId, TaskCreateRequest request);
    BulkTaskCreateResponse createTasksBulk(UUID userId, BulkTaskCreateRequest request);
    PageResponse<TaskResponse> listTasks(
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
    );
    TaskResponse getTask(UUID userId, UUID taskId);
    TaskResponse updateTask(UUID userId, UUID taskId, TaskUpdateRequest request);
    void deleteTask(UUID userId, UUID taskId);
    TaskResponse updateStatus(UUID userId, UUID taskId, TaskStatusUpdateRequest request);
}
