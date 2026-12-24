package ai.taskpilot.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors
) {
    public static ErrorResponse of(int status, String error, String message, Instant now) {
        return new ErrorResponse(now, status, error, message, Map.of());
    }
}
