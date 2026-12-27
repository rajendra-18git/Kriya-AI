package ai.taskpilot.briefing.service;

import ai.taskpilot.ai.client.SarvamAiClient;
import ai.taskpilot.ai.dto.SarvamTtsResult;
import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.entity.AiUsage;
import ai.taskpilot.ai.repository.AiUsageRepository;
import ai.taskpilot.briefing.dto.BriefingRequest;
import ai.taskpilot.briefing.dto.BriefingResponse;
import ai.taskpilot.briefing.entity.BriefingCache;
import ai.taskpilot.briefing.repository.BriefingCacheRepository;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.exception.SarvamException;
import ai.taskpilot.language.LanguageCapability;
import ai.taskpilot.language.LanguageRegistry;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds daily briefings locally in English or Telugu (zero LLM cost).
 * Calls Sarvam bulbul:v4-flash TTS only on user request and caches audio on disk
 * keyed by (userId, date, language, model, contentHash).
 */
@Service
public class BriefingServiceImpl implements BriefingService {

    private static final Logger log = LoggerFactory.getLogger(BriefingServiceImpl.class);

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ScheduleBlockRepository blockRepository;
    private final BriefingCacheRepository cacheRepository;
    private final AiUsageRepository aiUsageRepository;
    private final SarvamAiClient sarvamAiClient;
    private final SarvamProperties properties;
    private final LanguageRegistry languageRegistry;
    private final Clock clock;
    private final String defaultTimezone;

    public BriefingServiceImpl(
            UserRepository userRepository,
            TaskRepository taskRepository,
            ScheduleBlockRepository blockRepository,
            BriefingCacheRepository cacheRepository,
            AiUsageRepository aiUsageRepository,
            SarvamAiClient sarvamAiClient,
            SarvamProperties properties,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this(userRepository, taskRepository, blockRepository, cacheRepository, aiUsageRepository,
                sarvamAiClient, properties, new LanguageRegistry(), clock, defaultTimezone);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public BriefingServiceImpl(
            UserRepository userRepository,
            TaskRepository taskRepository,
            ScheduleBlockRepository blockRepository,
            BriefingCacheRepository cacheRepository,
            AiUsageRepository aiUsageRepository,
            SarvamAiClient sarvamAiClient,
            SarvamProperties properties,
            LanguageRegistry languageRegistry,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.blockRepository = blockRepository;
        this.cacheRepository = cacheRepository;
        this.aiUsageRepository = aiUsageRepository;
        this.sarvamAiClient = sarvamAiClient;
        this.properties = properties;
        this.languageRegistry = languageRegistry;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional(readOnly = true)
    public BriefingResponse getWrittenBriefing(UUID userId, BriefingRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request != null && request.date() != null
                ? request.date()
                : Instant.now(clock).atZone(zoneId).toLocalDate();
        String lang = resolveLanguage(request, user);
        boolean ttsSupported = languageRegistry.isTtsSupported(lang);
        String fallbackCode = ttsSupported ? null : languageRegistry.getTtsFallbackLanguage(lang);
        String fallbackName = fallbackCode != null ? languageRegistry.displayName(fallbackCode) : null;
        String script = buildScript(user, date, zoneId, lang);
        String msg = ttsSupported
                ? null
                : "Voice output is not available for " + languageRegistry.displayName(lang)
                        + " on Bulbul. Showing written briefing — you can listen in " + fallbackName + ".";
        return new BriefingResponse(
                date.toString(), lang, script, null, null, false, false,
                ttsSupported, fallbackCode, fallbackName, properties.ttsModel(), msg
        );
    }

    @Override
    @Transactional
    public BriefingResponse getAudioBriefing(UUID userId, BriefingRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request != null && request.date() != null
                ? request.date()
                : Instant.now(clock).atZone(zoneId).toLocalDate();
        String lang = resolveLanguage(request, user);
        String model = properties.ttsModel();
        String script = buildScript(user, date, zoneId, lang);

        // 0. Check Bulbul TTS capability BEFORE making any API call
        if (!languageRegistry.isTtsSupported(lang)) {
            String fallbackCode = languageRegistry.getTtsFallbackLanguage(lang);
            String fallbackName = languageRegistry.displayName(fallbackCode);
            return new BriefingResponse(
                    date.toString(), lang, script, null, null, false, false,
                    false, fallbackCode, fallbackName, model,
                    "Voice output is not officially supported for " + languageRegistry.displayName(lang)
                            + " on Sarvam Bulbul. Showing written briefing instead — switch to "
                            + fallbackName + " or English for spoken audio."
            );
        }

        String contentHash = sha256(userId + "|" + date + "|" + lang + "|" + model + "|" + script);

        // 1. Check cache first (avoid repeated TTS charges!)
        Optional<BriefingCache> cachedOpt = cacheRepository
                .findByUserIdAndBriefingDateAndLanguageAndModelAndContentHash(userId, date, lang, model, contentHash);
        if (cachedOpt.isPresent()) {
            Path path = Path.of(cachedOpt.get().getFilePath());
            if (Files.exists(path)) {
                try {
                    byte[] bytes = Files.readAllBytes(path);
                    return new BriefingResponse(
                            date.toString(), lang, script,
                            Base64.getEncoder().encodeToString(bytes),
                            "audio/wav", true, true, model, null
                    );
                } catch (Exception ex) {
                    log.warn("Failed to read cached briefing audio, regenerating: {}", ex.getMessage());
                }
            }
        }

        // 2. Enforce budget limit with graceful written fallback
        if (properties.maxEstimatedSpendInr() != null && properties.maxEstimatedSpendInr().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal spend = aiUsageRepository.sumEstimatedCostByUserId(userId);
            if (spend.compareTo(properties.maxEstimatedSpendInr()) >= 0) {
                return new BriefingResponse(
                        date.toString(), lang, script, null, null, false, false, model,
                        "Estimated AI budget limit reached. Showing written briefing instead."
                );
            }
        }

        // 3. Call Sarvam TTS with graceful written fallback on failure
        try {
            SarvamTtsResult tts = sarvamAiClient.synthesizeSpeech(script, lang, properties.ttsSpeaker());
            saveCache(user, date, lang, model, contentHash, script, tts.audioWavBytes());
            recordUsage(user, tts.model(), script.length());
            return new BriefingResponse(
                    date.toString(), lang, script,
                    Base64.getEncoder().encodeToString(tts.audioWavBytes()),
                    "audio/wav", false, true, tts.model(), null
            );
        } catch (SarvamException ex) {
            log.warn("TTS briefing unavailable, returning written fallback: {}", ex.getMessage());
            return new BriefingResponse(
                    date.toString(), lang, script, null, null, false, false, model, ex.getMessage()
            );
        }
    }

    private void saveCache(User user, LocalDate date, String lang, String model, String hash, String script, byte[] wav) {
        try {
            Path dir = Path.of(properties.briefingCacheDir());
            Files.createDirectories(dir);
            Path filePath = dir.resolve(hash + ".wav");
            Files.write(filePath, wav);

            BriefingCache entry = new BriefingCache();
            entry.setUser(user);
            entry.setBriefingDate(date);
            entry.setLanguage(lang);
            entry.setModel(model);
            entry.setContentHash(hash);
            entry.setScriptText(script);
            entry.setFilePath(filePath.toString());
            cacheRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Could not persist briefing cache file: {}", ex.getMessage());
        }
    }

    private void recordUsage(User user, String model, int charCount) {
        AiUsage usage = new AiUsage();
        usage.setUser(user);
        usage.setOperation(AiOperation.TTS_BRIEFING);
        usage.setModel(model);
        usage.setInputTokens(charCount);
        usage.setOutputTokens(0);
        usage.setAudioDurationSeconds(BigDecimal.ZERO);
        BigDecimal cost = properties.ttsCostPerThousandCharsInr()
                .multiply(BigDecimal.valueOf(charCount))
                .divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP);
        usage.setEstimatedCost(cost);
        usage.setCreatedAt(Instant.now(clock));
        aiUsageRepository.save(usage);
    }

    private String buildScript(User user, LocalDate date, ZoneId zoneId, String lang) {
        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();
        Instant now = Instant.now(clock);

        List<Task> pending = taskRepository.findByUserIdAndStatusNot(user.getId(), TaskStatus.COMPLETED);
        List<ScheduleBlock> blocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(user.getId(), dayStart, dayEnd)
                .stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED && b.getTask().getStatus() != TaskStatus.COMPLETED)
                .toList();

        int remainingCount = pending.size();
        int plannedMinutes = blocks.stream()
                .mapToInt(b -> (int) Math.max(1, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes()))
                .sum();
        int capacity = (int) Math.max(0, Duration.between(user.getWorkingHoursStart(), user.getWorkingHoursEnd()).toMinutes());
        int freeMinutes = Math.max(0, capacity - plannedMinutes);

        Task highestPriority = pending.stream()
                .min(Comparator.comparingInt(t -> -priorityWeight(t.getPriority())))
                .orElse(null);

        ScheduleBlock nextBlock = blocks.stream()
                .filter(b -> !b.getEndTime().isBefore(now))
                .findFirst()
                .orElse(blocks.isEmpty() ? null : blocks.get(0));

        long urgentDeadlines = pending.stream()
                .filter(t -> t.getDeadline() != null && t.getDeadline().isBefore(now.plus(Duration.ofHours(24))))
                .count();

        String firstName = user.getName().split(" ")[0];
        return switch (lang) {
            case "te-IN" -> remainingCount == 0
                    ? "నమస్కారం " + firstName + "! ఈరోజు మీకు మిగిలిన పనులు ఏవీ లేవు. విశ్రాంతి తీసుకోండి లేదా కొత్త పనిని జోడించండి."
                    : "నమస్కారం " + firstName + "! మీకు " + remainingCount + " పనులు మిగిలి ఉన్నాయి. "
                            + (highestPriority != null ? "అత్యంత ప్రాధాన్యమైన పని " + highestPriority.getTitle() + ". " : "")
                            + (nextBlock != null ? "తదుపరి షెడ్యూల్ పని " + nextBlock.getTask().getTitle() + ". " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " పని గడువు త్వరలో ముగియనుంది. " : "")
                            + "మీకు ఈరోజు సుమారు " + freeMinutes + " నిమిషాల ఖాళీ సమయం అందుబాటులో ఉంది.";
            case "hi-IN" -> remainingCount == 0
                    ? "नमस्ते " + firstName + "! आज आपके लिए कोई शेष कार्य नहीं है।"
                    : "नमस्ते " + firstName + "! आपके " + remainingCount + " कार्य शेष हैं। "
                            + (highestPriority != null ? "सबसे महत्वपूर्ण कार्य " + highestPriority.getTitle() + " है। " : "")
                            + (nextBlock != null ? "अगला निर्धारित कार्य " + nextBlock.getTask().getTitle() + " है। " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " कार्य की समय सीमा 24 घंटे में है। " : "")
                            + "आपके पास लगभग " + freeMinutes + " मिनट का समय उपलब्ध है।";
            case "ta-IN" -> remainingCount == 0
                    ? "வணக்கம் " + firstName + "! இன்று மீதமுள்ள பணிகள் எதுவும் இல்லை."
                    : "வணக்கம் " + firstName + "! உங்களுக்கு " + remainingCount + " பணிகள் உள்ளன. "
                            + (highestPriority != null ? "முக்கியமான பணி " + highestPriority.getTitle() + ". " : "")
                            + (nextBlock != null ? "அடுத்த பணி " + nextBlock.getTask().getTitle() + ". " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " பணியின் காலக்கெடு விரைவில் முடிகிறது. " : "")
                            + "சுமார் " + freeMinutes + " நிமிடங்கள் மீதமுள்ளன.";
            case "kn-IN" -> remainingCount == 0
                    ? "ನಮಸ್ಕಾರ " + firstName + "! ಇಂದು ನಿಮಗೆ ಬಾಕಿ ಇರುವ ಕೆಲಸಗಳಿಲ್ಲ."
                    : "ನಮಸ್ಕಾರ " + firstName + "! ನಿಮಗೆ " + remainingCount + " ಕೆಲಸಗಳು ಬಾಕಿ ಇವೆ. "
                            + (highestPriority != null ? "ಮುಖ್ಯವಾದ ಕೆಲಸ " + highestPriority.getTitle() + ". " : "")
                            + (nextBlock != null ? "ಮುಂದಿನ ಕೆಲಸ " + nextBlock.getTask().getTitle() + ". " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " ಗಡುವು ಹತ್ತಿರದಲ್ಲಿದೆ. " : "")
                            + "ನಿಮಗೆ ಸುಮಾರು " + freeMinutes + " ನಿಮಿಷಗಳ ಸಮಯ ಲಭ್ಯವಿದೆ.";
            case "ml-IN" -> remainingCount == 0
                    ? "നമസ്കാരം " + firstName + "! ഇന്ന് ബാക്കിയുള്ള ജോലികളൊന്നുമില്ല."
                    : "നമസ്കാരം " + firstName + "! നിങ്ങൾക്ക് " + remainingCount + " ജോലികൾ ബാക്കിയുണ്ട്. "
                            + (highestPriority != null ? "പ്രധാന ജോലി " + highestPriority.getTitle() + " ആണ്. " : "")
                            + (nextBlock != null ? "അടുത്തത് " + nextBlock.getTask().getTitle() + " ആരംഭിക്കാം. " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " അവസാന തീയതി അടുത്തിരിക്കുന്നു. " : "")
                            + "ഏകദേശം " + freeMinutes + " മിനിറ്റ് ലഭ്യമാണ്.";
            case "bn-IN" -> remainingCount == 0
                    ? "নমস্কার " + firstName + "! আজ আপনার কোনো বাকি কাজ নেই।"
                    : "নমস্কার " + firstName + "! আপনার " + remainingCount + "টি কাজ বাকি আছে। "
                            + (highestPriority != null ? "সবচেয়ে গুরুত্বপূর্ণ কাজ " + highestPriority.getTitle() + "। " : "")
                            + (nextBlock != null ? "পরবর্তী কাজ " + nextBlock.getTask().getTitle() + "। " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + "টি কাজের সময়সীমা ২৪ ঘণ্টার মধ্যে। " : "")
                            + "আপনার হাতে প্রায় " + freeMinutes + " মিনিট সময় আছে।";
            case "mr-IN" -> remainingCount == 0
                    ? "नमस्कार " + firstName + "! आज तुमची कोणतीही प्रलंबित कामे नाहीत."
                    : "नमस्कार " + firstName + "! तुमची " + remainingCount + " कामे बाकी आहेत. "
                            + (highestPriority != null ? "सर्वात महत्त्वाचे काम " + highestPriority.getTitle() + " आहे. " : "")
                            + (nextBlock != null ? "पुढचे काम " + nextBlock.getTask().getTitle() + " आहे. " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " कामाची मुदत जवळ आली आहे. " : "")
                            + "तुमच्याकडे सुमारे " + freeMinutes + " मिनिटे उपलब्ध आहेत.";
            case "gu-IN" -> remainingCount == 0
                    ? "નમસ્તે " + firstName + "! આજે તમારું કોઈ બાકી કામ નથી."
                    : "નમસ્તે " + firstName + "! તમારા " + remainingCount + " કામ બાકી છે. "
                            + (highestPriority != null ? "સૌથી મહત્વનું કામ " + highestPriority.getTitle() + " છે. " : "")
                            + (nextBlock != null ? "આગળનું કામ " + nextBlock.getTask().getTitle() + " છે. " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " કામની અંતિમ તારીખ નજીક છે. " : "")
                            + "તમારી પાસે અંદાજે " + freeMinutes + " મિનિટ ઉપલબ્ધ છે.";
            case "pa-IN" -> remainingCount == 0
                    ? "ਸਤ ਸ੍ਰੀ ਅਕਾਲ " + firstName + "! ਅੱਜ ਤੁਹਾਡਾ ਕੋਈ ਬਾਕੀ ਕੰਮ ਨਹੀਂ ਹੈ।"
                    : "ਸਤ ਸ੍ਰੀ ਅਕਾਲ " + firstName + "! ਤੁਹਾਡੇ " + remainingCount + " ਕੰਮ ਬਾਕੀ ਹਨ। "
                            + (highestPriority != null ? "ਸਭ ਤੋਂ ਜ਼ਰੂਰੀ ਕੰਮ " + highestPriority.getTitle() + " ਹੈ। " : "")
                            + (nextBlock != null ? "ਅਗਲਾ ਕੰਮ " + nextBlock.getTask().getTitle() + " ਹੈ। " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + " ਕੰਮ ਦੀ ਆਖਰੀ ਮਿਤੀ ਨੇੜੇ ਹੈ। " : "")
                            + "ਤੁਹਾਡੇ ਕੋਲ ਲਗਭਗ " + freeMinutes + " ਮਿੰਟ ਉਪਲਬਧ ਹਨ।";
            case "od-IN" -> remainingCount == 0
                    ? "ନମସ୍କାର " + firstName + "! ଆଜି ଆପଣଙ୍କର କୌଣସି ବାକି କାମ ନାହିଁ।"
                    : "ନମସ୍କାର " + firstName + "! ଆପଣଙ୍କର " + remainingCount + "ଟି କାମ ବାକି ଅଛି। "
                            + (highestPriority != null ? "ସବୁଠାରୁ ଗୁରୁତ୍ୱପୂର୍ଣ୍ଣ କାମ " + highestPriority.getTitle() + "। " : "")
                            + (nextBlock != null ? "ପରବର୍ତ୍ତୀ କାମ " + nextBlock.getTask().getTitle() + "। " : "")
                            + (urgentDeadlines > 0 ? urgentDeadlines + "ଟି କାମର ସମୟସୀମା ପାଖେଇ ଆସିଛି। " : "")
                            + "ଆପଣଙ୍କ ପାଖରେ ପ୍ରାୟ " + freeMinutes + " ମିନିଟ୍ ସମୟ ଅଛି।";
            default -> {
                if (remainingCount == 0) {
                    yield "Good day, " + firstName + "! You have no remaining tasks right now. Enjoy your free time or plan your next goal.";
                }
                yield "Good day, " + firstName + "! You have " + remainingCount
                        + (remainingCount == 1 ? " remaining task. " : " remaining tasks. ")
                        + (highestPriority != null ? "Your highest priority is " + highestPriority.getTitle() + ". " : "")
                        + (nextBlock != null ? "Start with " + nextBlock.getTask().getTitle() + " next. " : "")
                        + (urgentDeadlines > 0 ? "You have " + urgentDeadlines + " deadline due within 24 hours. " : "")
                        + "You have " + freeMinutes + " minutes of unscheduled working time remaining.";
            }
        };
    }

    private int priorityWeight(TaskPriority priority) {
        if (priority == null) return 2;
        return switch (priority) {
            case URGENT -> 4;
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private String resolveLanguage(BriefingRequest request, User user) {
        String requested = (request != null && request.language() != null && !request.language().isBlank())
                ? request.language().trim()
                : user.getPreferredLanguage();
        return languageRegistry.resolveResponseLanguage(requested, user.getPreferredLanguage());
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
