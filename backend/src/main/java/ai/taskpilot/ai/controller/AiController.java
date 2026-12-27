package ai.taskpilot.ai.controller;

import ai.taskpilot.ai.dto.AiUsageSummaryResponse;
import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import ai.taskpilot.ai.dto.TranscribeResponse;
import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.ai.service.SpeechToTextService;
import ai.taskpilot.ai.service.TaskExtractionService;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ai")
@Tag(name = "AI Intelligence", description = "Sarvam AI speech-to-text, task extraction, and estimated usage tracking")
public class AiController {

    private final TaskExtractionService taskExtractionService;
    private final SpeechToTextService speechToTextService;
    private final AiUsageRepository aiUsageRepository;
    private final SarvamProperties sarvamProperties;
    private final Clock clock;

    public AiController(
            TaskExtractionService taskExtractionService,
            SpeechToTextService speechToTextService,
            AiUsageRepository aiUsageRepository,
            SarvamProperties sarvamProperties,
            Clock clock
    ) {
        this.taskExtractionService = taskExtractionService;
        this.speechToTextService = speechToTextService;
        this.aiUsageRepository = aiUsageRepository;
        this.sarvamProperties = sarvamProperties;
        this.clock = clock;
    }

    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Transcribe pan-Indian or mixed-language audio using Sarvam saaras:v4 (auto-detect or explicit code)")
    public ResponseEntity<TranscribeResponse> transcribe(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "durationSeconds", required = false) Double durationSeconds,
            @RequestParam(value = "languageCode", defaultValue = "unknown") String languageCode,
            @RequestParam(value = "mode", defaultValue = "codemix") String mode
    ) {
        return ResponseEntity.ok(
                speechToTextService.transcribe(principal.id(), file, durationSeconds, languageCode, mode)
        );
    }

    @PostMapping("/extract-tasks")
    @Operation(summary = "Extract structured preview tasks from pan-Indian, Romanized, or mixed-language text")
    public ResponseEntity<ExtractTasksResponse> extractTasks(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ExtractTasksRequest request
    ) {
        return ResponseEntity.ok(taskExtractionService.extractTasks(principal.id(), principal.timezone(), request));
    }

    @GetMapping("/usage")
    @Operation(summary = "Get recorded AI request counts and locally estimated INR expenditure")
    public ResponseEntity<AiUsageSummaryResponse> usage(@AuthenticationPrincipal UserPrincipal principal) {
        long stt = aiUsageRepository.countByUserIdAndOperation(principal.id(), AiOperation.STT_TRANSCRIBE);
        long llm = aiUsageRepository.countByUserIdAndOperation(principal.id(), AiOperation.LLM_EXTRACT);
        long tts = aiUsageRepository.countByUserIdAndOperation(principal.id(), AiOperation.TTS_BRIEFING);
        long last24h = aiUsageRepository.countByUserIdAndCreatedAtAfter(
                principal.id(), Instant.now(clock).minusSeconds(86_400));
        BigDecimal spend = aiUsageRepository.sumEstimatedCostByUserId(principal.id());
        return ResponseEntity.ok(new AiUsageSummaryResponse(
                stt, llm, tts, last24h,
                sarvamProperties.dailyRequestLimit(),
                spend,
                sarvamProperties.maxEstimatedSpendInr(),
                true,
                "Locally estimated from recorded API requests and published Sarvam rates, not live account balance."
        ));
    }
}
