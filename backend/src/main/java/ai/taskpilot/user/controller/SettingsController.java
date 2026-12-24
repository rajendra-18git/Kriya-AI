package ai.taskpilot.user.controller;

import ai.taskpilot.security.UserPrincipal;
import ai.taskpilot.user.dto.SettingsUpdateRequest;
import ai.taskpilot.user.dto.UserResponse;
import ai.taskpilot.user.service.UserSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
@Tag(name = "Settings", description = "User language, timezone, and scheduling preferences")
public class SettingsController {

    private final UserSettingsService userSettingsService;

    public SettingsController(UserSettingsService userSettingsService) {
        this.userSettingsService = userSettingsService;
    }

    @GetMapping
    @Operation(summary = "Get current user settings")
    public ResponseEntity<UserResponse> get(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(userSettingsService.getSettings(principal.id()));
    }

    @PutMapping
    @Operation(summary = "Update user language, timezone, working hours, and break duration")
    public ResponseEntity<UserResponse> update(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SettingsUpdateRequest request
    ) {
        return ResponseEntity.ok(userSettingsService.updateSettings(principal.id(), request));
    }
}
