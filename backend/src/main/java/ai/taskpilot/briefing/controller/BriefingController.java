package ai.taskpilot.briefing.controller;

import ai.taskpilot.briefing.dto.BriefingRequest;
import ai.taskpilot.briefing.dto.BriefingResponse;
import ai.taskpilot.briefing.service.BriefingService;
import ai.taskpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/briefing")
@Tag(name = "Daily Briefing", description = "English and Telugu schedule briefings with cached Sarvam TTS")
public class BriefingController {

    private final BriefingService briefingService;

    public BriefingController(BriefingService briefingService) {
        this.briefingService = briefingService;
    }

    @PostMapping("/text")
    @Operation(summary = "Get the free written English or Telugu daily briefing")
    public ResponseEntity<BriefingResponse> textBriefing(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) BriefingRequest request
    ) {
        return ResponseEntity.ok(briefingService.getWrittenBriefing(principal.id(), request));
    }

    @PostMapping("/audio")
    @Operation(summary = "Generate or return cached Sarvam bulbul:v4-flash audio for the daily briefing")
    public ResponseEntity<BriefingResponse> audioBriefing(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) BriefingRequest request
    ) {
        return ResponseEntity.ok(briefingService.getAudioBriefing(principal.id(), request));
    }
}
