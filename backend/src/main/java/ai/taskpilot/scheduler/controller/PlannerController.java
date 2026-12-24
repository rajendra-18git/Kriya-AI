package ai.taskpilot.scheduler.controller;

import ai.taskpilot.scheduler.dto.ConfirmPlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanResponse;
import ai.taskpilot.scheduler.dto.PlannerResponse;
import ai.taskpilot.scheduler.dto.RescheduleActionRequest;
import ai.taskpilot.scheduler.dto.RescheduleSuggestionDto;
import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import ai.taskpilot.scheduler.service.PlannerService;
import ai.taskpilot.scheduler.service.RescheduleService;
import java.util.List;
import ai.taskpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/planner")
@Tag(name = "Daily Planner", description = "Deterministic Java daily scheduling engine")
public class PlannerController {

    private final PlannerService plannerService;
    private final RescheduleService rescheduleService;

    public PlannerController(PlannerService plannerService, RescheduleService rescheduleService) {
        this.plannerService = plannerService;
        this.rescheduleService = rescheduleService;
    }

    @GetMapping
    @Operation(summary = "Get the confirmed schedule and unscheduled tasks for a date")
    public ResponseEntity<PlannerResponse> getPlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(plannerService.getPlan(principal.id(), date));
    }

    @PostMapping("/generate")
    @Operation(summary = "Generate an unsaved daily schedule proposal without AI calls")
    public ResponseEntity<GeneratePlanResponse> generate(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody GeneratePlanRequest request
    ) {
        return ResponseEntity.ok(plannerService.generateProposal(principal.id(), request));
    }

    @PostMapping("/confirm")
    @Operation(summary = "Revalidate and persist a user-approved daily schedule")
    public ResponseEntity<PlannerResponse> confirm(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ConfirmPlanRequest request
    ) {
        return ResponseEntity.ok(plannerService.confirmPlan(principal.id(), request));
    }

    @GetMapping("/reschedule-suggestions")
    @Operation(summary = "List smart rescheduling proposals for elapsed unfinished blocks")
    public ResponseEntity<List<RescheduleSuggestionDto>> rescheduleSuggestions(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(rescheduleService.getSuggestions(principal.id()));
    }

    @PostMapping("/reschedule")
    @Operation(summary = "Accept, edit, or reject a smart rescheduling proposal")
    public ResponseEntity<ScheduleBlockResponse> reschedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RescheduleActionRequest request
    ) {
        return ResponseEntity.ok(rescheduleService.applyAction(principal.id(), request));
    }
}
