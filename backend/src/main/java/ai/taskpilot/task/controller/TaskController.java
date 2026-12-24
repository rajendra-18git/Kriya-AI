package ai.taskpilot.task.controller;

import ai.taskpilot.common.PageResponse;
import ai.taskpilot.security.UserPrincipal;
import ai.taskpilot.task.dto.BulkTaskCreateRequest;
import ai.taskpilot.task.dto.BulkTaskCreateResponse;
import ai.taskpilot.task.dto.TaskCreateRequest;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.dto.TaskStatusUpdateRequest;
import ai.taskpilot.task.dto.TaskUpdateRequest;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
@Tag(name = "Tasks", description = "Task CRUD, bulk creation, filtering, and status tracking")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    @Operation(summary = "Create a new task")
    public ResponseEntity<TaskResponse> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TaskCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(principal.id(), request));
    }

    @PostMapping("/bulk")
    @Operation(summary = "Save multiple user-approved tasks in a single transaction")
    public ResponseEntity<BulkTaskCreateResponse> createBulk(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BulkTaskCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTasksBulk(principal.id(), request));
    }

    @GetMapping
    @Operation(summary = "List tasks with views, search, priority/status filters, sorting, and pagination")
    public ResponseEntity<PageResponse<TaskResponse>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String view,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return ResponseEntity.ok(taskService.listTasks(
                principal.id(), principal.timezone(), view, priority, status, search, page, size, sortBy, sortDir
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single task owned by the current user")
    public ResponseEntity<TaskResponse> get(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(taskService.getTask(principal.id(), id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a task owned by the current user")
    public ResponseEntity<TaskResponse> update(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody TaskUpdateRequest request
    ) {
        return ResponseEntity.ok(taskService.updateTask(principal.id(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a task owned by the current user")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        taskService.deleteTask(principal.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update task completion status")
    public ResponseEntity<TaskResponse> updateStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody TaskStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(taskService.updateStatus(principal.id(), id, request));
    }
}
