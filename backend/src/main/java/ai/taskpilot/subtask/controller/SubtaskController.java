package ai.taskpilot.subtask.controller;

import ai.taskpilot.security.UserPrincipal;
import ai.taskpilot.subtask.dto.SubtaskResponse;
import ai.taskpilot.subtask.dto.SubtaskStatusUpdateRequest;
import ai.taskpilot.subtask.service.SubtaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subtasks")
@Tag(name = "Subtasks", description = "Subtask checklist status updates")
public class SubtaskController {

    private final SubtaskService subtaskService;

    public SubtaskController(SubtaskService subtaskService) {
        this.subtaskService = subtaskService;
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Toggle subtask completion status")
    public ResponseEntity<SubtaskResponse> updateStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody SubtaskStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(subtaskService.updateStatus(principal.id(), id, request));
    }
}
