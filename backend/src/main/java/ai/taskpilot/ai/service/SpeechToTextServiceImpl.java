package ai.taskpilot.ai.service;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamSttResult;
import ai.taskpilot.ai.dto.TranscribeResponse;
import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.entity.AiUsage;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.language.LanguageCapability;
import ai.taskpilot.language.LanguageRegistry;
import ai.taskpilot.security.AiRateLimiter;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Transcribes user audio via Sarvam saaras:v4 (mode=codemix, auto language detect).
 * Audio bytes are streamed in memory and NEVER stored to disk or PostgreSQL.
 */
@Service
public class SpeechToTextServiceImpl implements SpeechToTextService {

    private static final long MAX_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> ALLOWED_PREFIXES = Set.of(
            "audio/", "video/webm", "application/octet-stream"
    );

    private final SarvamAiClient sarvamAiClient;
    private final AiUsageRepository aiUsageRepository;
    private final UserRepository userRepository;
    private final AiRateLimiter rateLimiter;
    private final SarvamProperties properties;
    private final LanguageRegistry languageRegistry;
    private final Clock clock;

    public SpeechToTextServiceImpl(
            SarvamAiClient sarvamAiClient,
            AiUsageRepository aiUsageRepository,
            UserRepository userRepository,
            AiRateLimiter rateLimiter,
            SarvamProperties properties,
            Clock clock
    ) {
        this(sarvamAiClient, aiUsageRepository, userRepository, rateLimiter, properties, new LanguageRegistry(), clock);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public SpeechToTextServiceImpl(
            SarvamAiClient sarvamAiClient,
            AiUsageRepository aiUsageRepository,
            UserRepository userRepository,
            AiRateLimiter rateLimiter,
            SarvamProperties properties,
            LanguageRegistry languageRegistry,
            Clock clock
    ) {
        this.sarvamAiClient = sarvamAiClient;
        this.aiUsageRepository = aiUsageRepository;
        this.userRepository = userRepository;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.languageRegistry = languageRegistry;
        this.clock = clock;
    }

    @Override
    @Transactional
    public TranscribeResponse transcribe(
            UUID userId,
            MultipartFile file,
            Double clientDurationSeconds,
            String languageCode,
            String mode
    ) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Audio file is empty or missing");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("Audio file exceeds the 10 MB limit");
        }
        String contentType = file.getContentType();
        if (contentType != null && ALLOWED_PREFIXES.stream().noneMatch(contentType.toLowerCase()::startsWith)) {
            throw ApiException.badRequest("Unsupported audio format: " + contentType);
        }

        double maxSec = properties.maxAudioSeconds() > 0 ? properties.maxAudioSeconds() : 30.0;
        double durationSec = (clientDurationSeconds != null && clientDurationSeconds > 0)
                ? clientDurationSeconds
                : 0.0;
        if (durationSec > maxSec + 1.0) {
            throw ApiException.badRequest("Recording exceeds the maximum allowed duration of " + (int) maxSec + " seconds");
        }

        rateLimiter.checkAndAcquire(userId);
        enforceLimits(userId);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("Unable to read uploaded audio file");
        }

        String safeMode = (mode == null || mode.isBlank()) ? "codemix" : mode.trim();
        String safeLang = languageRegistry.resolveSttLanguageCode(languageCode);
        if (safeLang == null) {
            throw ApiException.badRequest("Unsupported speech recognition language code: " + languageCode);
        }

        SarvamSttResult result = sarvamAiClient.transcribeAudio(bytes, file.getOriginalFilename(), safeLang, safeMode);

        double billedDuration = durationSec > 0 ? durationSec : 15.0; // conservative estimate when client omits duration
        recordUsage(userId, result.model(), billedDuration);

        if (result.transcript().isBlank()) {
            throw ApiException.unprocessable("No speech could be transcribed from the recording. Please try speaking again or type manually.");
        }

        String detectedCode = (result.detectedLanguage() == null || result.detectedLanguage().isBlank())
                ? safeLang
                : result.detectedLanguage();
        LanguageCapability cap = languageRegistry.findByCode(detectedCode).orElse(null);

        return new TranscribeResponse(
                result.transcript(),
                detectedCode,
                cap != null ? cap.name() : detectedCode,
                cap != null ? cap.nativeName() : detectedCode,
                safeLang,
                cap != null && cap.llmSupported(),
                cap != null && cap.ttsSupported(),
                durationSec,
                result.model()
        );
    }

    private void enforceLimits(UUID userId) {
        if (properties.dailyRequestLimit() > 0) {
            long last24h = aiUsageRepository.countByUserIdAndCreatedAtAfter(userId, Instant.now(clock).minusSeconds(86_400));
            if (last24h >= properties.dailyRequestLimit()) {
                throw ApiException.tooManyRequests("Daily AI request limit reached. Please enter tasks manually.");
            }
        }
        if (properties.maxEstimatedSpendInr() != null && properties.maxEstimatedSpendInr().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal spend = aiUsageRepository.sumEstimatedCostByUserId(userId);
            if (spend != null && spend.compareTo(properties.maxEstimatedSpendInr()) >= 0) {
                throw ApiException.tooManyRequests("Estimated AI budget limit reached. Please use manual entry or deterministic planning.");
            }
        }
    }

    private void recordUsage(UUID userId, String model, double seconds) {
        User user = userRepository.getReferenceById(userId);
        AiUsage usage = new AiUsage();
        usage.setUser(user);
        usage.setOperation(AiOperation.STT_TRANSCRIBE);
        usage.setModel(model);
        usage.setInputTokens(0);
        usage.setOutputTokens(0);
        usage.setAudioDurationSeconds(BigDecimal.valueOf(seconds).setScale(2, RoundingMode.HALF_UP));
        BigDecimal cost = properties.sttCostPerMinuteInr()
                .multiply(BigDecimal.valueOf(seconds))
                .divide(BigDecimal.valueOf(60), 6, RoundingMode.HALF_UP);
        usage.setEstimatedCost(cost);
        usage.setCreatedAt(Instant.now(clock));
        aiUsageRepository.save(usage);
    }
}
