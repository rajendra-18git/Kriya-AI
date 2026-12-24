package ai.taskpilot.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.sarvam")
public record SarvamProperties(
        String apiKey,
        String baseUrl,
        String sttModel,
        String llmModel,
        String ttsModel,
        String ttsSpeaker,
        int connectTimeoutMs,
        int readTimeoutMs,
        int maxTokens,
        double temperature,
        int dailyRequestLimit,
        int requestsPerMinuteLimit,
        BigDecimal inputCostPerMillionInr,
        BigDecimal outputCostPerMillionInr,
        BigDecimal sttCostPerMinuteInr,
        BigDecimal ttsCostPerThousandCharsInr,
        String briefingCacheDir,
        int maxAudioSeconds,
        BigDecimal maxEstimatedSpendInr
) {
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("replace-with-");
    }
}
