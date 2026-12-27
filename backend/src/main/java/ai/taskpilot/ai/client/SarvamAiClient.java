package ai.taskpilot.ai.client;

import ai.taskpilot.ai.dto.SarvamChatResult;
import ai.taskpilot.ai.dto.SarvamSttResult;
import ai.taskpilot.ai.dto.SarvamTtsResult;
import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.SarvamException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Reusable HTTP client for Sarvam AI APIs using Spring RestClient.
 * Never logs API keys or raw sensitive payloads.
 */
@Component
public class SarvamAiClient {

    private static final Logger log = LoggerFactory.getLogger(SarvamAiClient.class);

    private final RestClient restClient;
    private final SarvamProperties properties;

    public SarvamAiClient(RestClient sarvamRestClient, SarvamProperties properties) {
        this.restClient = sarvamRestClient;
        this.properties = properties;
    }

    public SarvamChatResult chatJsonCompletion(String systemPrompt, String userPrompt, Map<String, Object> jsonSchema) {
        if (!properties.isConfigured()) {
            throw new SarvamException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SARVAM_NOT_CONFIGURED",
                    "Sarvam AI is not configured. Set SARVAM_API_KEY on the backend or create tasks manually."
            );
        }

        // Use json_object mode: live testing showed sarvam-105b returns compact, reliable JSON
        // with finish_reason=stop in json_object mode, whereas strict json_schema triggers truncation
        // and missing-field artifacts. All responses remain strictly validated by typed Java DTOs.
        Map<String, Object> responseFormat = Map.of("type", "json_object");

        Map<String, Object> body = Map.of(
                "model", properties.llmModel(),
                "temperature", properties.temperature(),
                "max_tokens", properties.maxTokens(),
                "response_format", responseFormat,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        try {
            JsonNode response = restClient.post()
                    .uri("/v2/chat/completions")
                    .header("api-subscription-key", properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Empty response from Sarvam AI");
            }

            JsonNode choices = response.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Sarvam AI returned no choices");
            }

            String content = choices.get(0).path("message").path("content").asText(null);
            if (content == null || content.isBlank()) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Sarvam AI returned empty message content");
            }
            String finishReason = choices.get(0).path("finish_reason").asText("");
            if ("length".equalsIgnoreCase(finishReason)) {
                log.warn("Sarvam AI response was truncated at max_tokens={}", properties.maxTokens());
            }
            content = sanitizeJsonContent(content);

            JsonNode usage = response.path("usage");
            int promptTokens = usage.path("prompt_tokens").asInt(0);
            int completionTokens = usage.path("completion_tokens").asInt(0);
            String model = response.path("model").asText(properties.llmModel());

            return new SarvamChatResult(model, content, promptTokens, completionTokens);
        } catch (RestClientResponseException ex) {
            throw mapHttpError(ex);
        } catch (ResourceAccessException ex) {
            log.warn("Sarvam AI request timed out or failed network access: {}", ex.getMessage());
            throw new SarvamException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "SARVAM_TIMEOUT",
                    "Sarvam AI request timed out. Please try again or add tasks manually.",
                    ex
            );
        }
    }

    public SarvamSttResult transcribeAudio(byte[] audioBytes, String filename, String languageCode, String mode) {
        if (!properties.isConfigured()) {
            throw new SarvamException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SARVAM_NOT_CONFIGURED",
                    "Sarvam AI is not configured. Set SARVAM_API_KEY on the backend or type tasks manually."
            );
        }

        String safeName = (filename == null || filename.isBlank()) ? "recording.webm" : filename;
        ByteArrayResource resource = new ByteArrayResource(audioBytes) {
            @Override
            public String getFilename() {
                return safeName;
            }
        };

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", resource);
        form.add("model", properties.sttModel());
        form.add("language_code", (languageCode == null || languageCode.isBlank()) ? "unknown" : languageCode);
        form.add("mode", (mode == null || mode.isBlank()) ? "codemix" : mode);

        try {
            JsonNode response = restClient.post()
                    .uri("/speech-to-text")
                    .header("api-subscription-key", properties.apiKey())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Empty response from Sarvam STT");
            }
            String transcript = response.path("transcript").asText("").trim();
            String detectedLang = response.path("language_code").asText("unknown");
            return new SarvamSttResult(properties.sttModel(), transcript, detectedLang);
        } catch (RestClientResponseException ex) {
            throw mapHttpError(ex);
        } catch (ResourceAccessException ex) {
            log.warn("Sarvam STT request timed out: {}", ex.getMessage());
            throw new SarvamException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "SARVAM_TIMEOUT",
                    "Voice transcription timed out. Please try again or enter tasks manually.",
                    ex
            );
        }
    }

    public SarvamTtsResult synthesizeSpeech(String text, String languageCode, String speaker) {
        if (!properties.isConfigured()) {
            throw new SarvamException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SARVAM_NOT_CONFIGURED",
                    "Sarvam TTS is not configured. Read the written briefing below."
            );
        }

        Map<String, Object> body = Map.of(
                "model", properties.ttsModel(),
                "text", text,
                "target_language_code", languageCode,
                "speaker", (speaker == null || speaker.isBlank()) ? properties.ttsSpeaker() : speaker,
                "pace", 1.0,
                "speech_sample_rate", 24000
        );

        try {
            JsonNode response = restClient.post()
                    .uri("/text-to-speech")
                    .header("api-subscription-key", properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || !response.path("audios").isArray() || response.path("audios").isEmpty()) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Sarvam TTS returned no audio");
            }

            String base64Audio = response.path("audios").get(0).asText("");
            if (base64Audio.isBlank()) {
                throw new SarvamException(HttpStatus.BAD_GATEWAY, "SARVAM_EMPTY_RESPONSE", "Sarvam TTS audio payload was empty");
            }
            byte[] wavBytes = Base64.getDecoder().decode(base64Audio);
            String requestId = response.path("request_id").asText("");
            return new SarvamTtsResult(properties.ttsModel(), requestId, wavBytes);
        } catch (RestClientResponseException ex) {
            throw mapHttpError(ex);
        } catch (ResourceAccessException ex) {
            log.warn("Sarvam TTS request timed out: {}", ex.getMessage());
            throw new SarvamException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "SARVAM_TIMEOUT",
                    "Voice briefing synthesis timed out. Read the written briefing below.",
                    ex
            );
        }
    }

    /**
     * Cleans common LLM JSON wrappers (<think>...</think>, markdown fences, or surrounding prose)
     * without inventing or altering JSON fields.
     */
    static String sanitizeJsonContent(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?\\s*", "");
            cleaned = cleaned.replaceFirst("\\s*```$", "").trim();
        }
        if (!cleaned.startsWith("{")) {
            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1).trim();
            }
        }
        return cleaned;
    }

    private SarvamException mapHttpError(RestClientResponseException ex) {
        int code = ex.getStatusCode().value();
        log.warn("Sarvam AI returned HTTP {}", code);
        return switch (code) {
            case 401, 403 -> new SarvamException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SARVAM_AUTH_FAILED",
                    "Sarvam API credentials are invalid or unauthorized."
            );
            case 402 -> new SarvamException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SARVAM_CREDITS_EXHAUSTED",
                    "Sarvam AI credits are exhausted. Manual task creation remains available."
            );
            case 429 -> new SarvamException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "SARVAM_RATE_LIMITED",
                    "Sarvam AI rate limit reached. Please wait a moment and try again."
            );
            default -> new SarvamException(
                    HttpStatus.BAD_GATEWAY,
                    "SARVAM_UPSTREAM_ERROR",
                    "Sarvam AI service is temporarily unavailable (HTTP " + code + ")."
            );
        };
    }
}
