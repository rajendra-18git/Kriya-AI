package ai.taskpilot.security;

import ai.taskpilot.config.SarvamProperties;
import ai.taskpilot.exception.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Simple in-memory per-user sliding-window rate limiter for AI endpoints.
 * Keeps Phase 2 free of Redis while protecting Sarvam credit budget.
 */
@Component
public class AiRateLimiter {

    private final ConcurrentHashMap<UUID, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();
    private final int maxRequestsPerMinute;
    private final Clock clock;

    public AiRateLimiter(SarvamProperties props, Clock clock) {
        this.maxRequestsPerMinute = Math.max(1, props.requestsPerMinuteLimit());
        this.clock = clock;
    }

    public void checkAndAcquire(UUID userId) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minusSeconds(60);
        Deque<Instant> window = requestTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
                window.pollFirst();
            }
            if (window.size() >= maxRequestsPerMinute) {
                throw ApiException.tooManyRequests("AI rate limit exceeded. Please wait a minute before trying again.");
            }
            window.addLast(now);
        }
    }
}
