package ai.taskpilot.ai.dto;

import java.math.BigDecimal;

public record AiUsageSummaryResponse(
        long sttRequests,
        long extractionRequests,
        long ttsRequests,
        long requestsLast24Hours,
        int dailyRequestLimit,
        BigDecimal estimatedSpendInr,
        BigDecimal maxEstimatedSpendInr,
        boolean costIsEstimate,
        String note
) {
}
