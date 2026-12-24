package ai.taskpilot.focus.controller;

import ai.taskpilot.focus.dto.FinishFocusRequest;
import ai.taskpilot.focus.dto.FocusRecommendationResponse;
import ai.taskpilot.focus.dto.FocusSessionResponse;
import ai.taskpilot.focus.dto.StartFocusRequest;
import ai.taskpilot.focus.service.FocusService;
import ai.taskpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/focus")
@Tag(name = "Focus Mode", description = "Anti-procrastination focus sessions and task recommendations")
public class FocusController {

    private final FocusService focusService;

    public FocusController(FocusService focusService) {
        this.focusService = focusService;
    }

    @GetMapping("/recommendation")
    @Operation(summary = "Get the recommended next task to focus on")
    public ResponseEntity<FocusRecommendationResponse> recommend(@AuthenticationPrincipal UserPrincipal principal) {
        return focusService.recommend(principal.id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/active")
    @Operation(summary = "Get the user's active or paused focus session if any")
    public ResponseEntity<FocusSessionResponse> active(@AuthenticationPrincipal UserPrincipal principal) {
        return focusService.getActiveSession(principal.id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/start")
    @Operation(summary = "Start a persisted focus session")
    public ResponseEntity<FocusSessionResponse> start(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody StartFocusRequest request
    ) {
        return ResponseEntity.ok(focusService.start(principal.id(), request));
    }

    @PostMapping("/{id}/pause")
    @Operation(summary = "Pause an active focus session")
    public ResponseEntity<FocusSessionResponse> pause(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(focusService.pause(principal.id(), id));
    }

    @PostMapping("/{id}/resume")
    @Operation(summary = "Resume a paused focus session")
    public ResponseEntity<FocusSessionResponse> resume(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(focusService.resume(principal.id(), id));
    }

    @PostMapping("/{id}/finish")
    @Operation(summary = "Finish a focus session without auto-completing unfinished tasks")
    public ResponseEntity<FocusSessionResponse> finish(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @RequestBody(required = false) FinishFocusRequest request
    ) {
        return ResponseEntity.ok(focusService.finish(principal.id(), id, request));
    }
}
