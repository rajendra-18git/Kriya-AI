package ai.taskpilot.agent.controller;

import ai.taskpilot.agent.dto.AgentExecutionResponse;
import ai.taskpilot.agent.dto.AgentOverviewResponse;
import ai.taskpilot.agent.dto.ApplySubtasksRequest;
import ai.taskpilot.agent.dto.ApproveExecutionRequest;
import ai.taskpilot.agent.dto.ClarifyExecutionRequest;
import ai.taskpilot.agent.dto.ClassifyTaskRequest;
import ai.taskpilot.agent.dto.ClassifyTaskResponse;
import ai.taskpilot.agent.dto.CreateExecutionRequest;
import ai.taskpilot.agent.dto.NextActionRecommendation;
import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.service.ActionOrchestratorService;
import ai.taskpilot.agent.tool.ActionTool;
import ai.taskpilot.common.PageResponse;
import ai.taskpilot.security.UserPrincipal;
import ai.taskpilot.task.dto.TaskResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent")
@Tag(name = "Kriya Action Agent", description = "Tool-based execution agent for classifying tasks and generating reviewable digital outputs")
public class ActionAgentController {

    private final ActionOrchestratorService orchestratorService;

    public ActionAgentController(ActionOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @GetMapping("/tools")
    @Operation(summary = "List registered Action Agent tools and their required parameters")
    public ResponseEntity<List<ToolDefinitionResponse>> listTools() {
        return ResponseEntity.ok(orchestratorService.listTools());
    }

    @PostMapping("/classify")
    @Operation(summary = "Classify a single task into HUMAN_ONLY, AI_EXECUTABLE, or HYBRID with allowed actionType")
    public ResponseEntity<ClassifyTaskResponse> classify(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ClassifyTaskRequest request
    ) {
        return ResponseEntity.ok(orchestratorService.classify(principal.id(), request));
    }

    @PostMapping("/executions")
    @Operation(summary = "Create and execute a registered Action Agent tool (returns NEEDS_INPUT if required fields are missing)")
    public ResponseEntity<AgentExecutionResponse> createExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateExecutionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orchestratorService.createAndRunExecution(principal.id(), request));
    }

    @GetMapping("/executions")
    @Operation(summary = "List the authenticated user's Action Agent execution history")
    public ResponseEntity<PageResponse<AgentExecutionResponse>> listExecutions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(orchestratorService.listExecutions(principal.id(), page, size));
    }

    @GetMapping("/executions/{id}")
    @Operation(summary = "Get details and output for a single Action Agent execution")
    public ResponseEntity<AgentExecutionResponse> getExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(orchestratorService.getExecution(principal.id(), id));
    }

    @PostMapping("/executions/{id}/clarify")
    @Operation(summary = "Provide missing parameters for a NEEDS_INPUT execution and run it")
    public ResponseEntity<AgentExecutionResponse> clarifyExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ClarifyExecutionRequest request
    ) {
        return ResponseEntity.ok(orchestratorService.clarifyExecution(principal.id(), id, request));
    }

    @PostMapping("/executions/{id}/approve")
    @Operation(summary = "Approve (with optional edits and optional task completion) or reject generated output")
    public ResponseEntity<AgentExecutionResponse> approveExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ApproveExecutionRequest request
    ) {
        return ResponseEntity.ok(orchestratorService.approveExecution(principal.id(), id, request));
    }

    @PostMapping("/executions/{id}/retry")
    @Operation(summary = "Retry a failed, cancelled, or awaiting-approval execution")
    public ResponseEntity<AgentExecutionResponse> retryExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(orchestratorService.retryExecution(principal.id(), id));
    }

    @PostMapping("/executions/{id}/cancel")
    @Operation(summary = "Cancel a non-approved execution")
    public ResponseEntity<AgentExecutionResponse> cancelExecution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(orchestratorService.cancelExecution(principal.id(), id));
    }

    @GetMapping("/executions/{id}/download")
    @Operation(summary = "Download the generated output (Markdown, text, or .ics)")
    public ResponseEntity<byte[]> downloadOutput(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        ActionTool.DownloadPayload payload = orchestratorService.downloadExecutionOutput(principal.id(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @PostMapping("/executions/{id}/apply-subtasks")
    @Operation(summary = "Persist user-approved subtasks from a BREAK_DOWN_TASK execution onto a task (appends by default)")
    public ResponseEntity<TaskResponse> applySubtasks(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ApplySubtasksRequest request
    ) {
        return ResponseEntity.ok(orchestratorService.applySubtasks(principal.id(), id, request));
    }

    @GetMapping("/calendar/export")
    @Operation(summary = "Export confirmed daily schedule blocks as a multi-event RFC 5545 .ics calendar file")
    public ResponseEntity<byte[]> exportDailyScheduleIcs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        ActionTool.DownloadPayload payload = orchestratorService.exportDailyScheduleIcs(principal.id(), date);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @GetMapping("/overview")
    @Operation(summary = "Get real Action Agent execution counts from database records")
    public ResponseEntity<AgentOverviewResponse> getOverview(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(orchestratorService.getOverview(principal.id()));
    }

    @GetMapping("/next-action")
    @Operation(summary = "Get deterministic recommended next action across approvals, inputs, and pending tasks (0 AI cost)")
    public ResponseEntity<NextActionRecommendation> getNextAction(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(orchestratorService.getNextAction(principal.id()));
    }
}
