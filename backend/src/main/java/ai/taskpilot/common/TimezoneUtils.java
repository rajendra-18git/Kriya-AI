package ai.taskpilot.common;

import java.time.ZoneId;
import java.util.Set;

public final class TimezoneUtils {

    private static final Set<String> VALID_ZONES = ZoneId.getAvailableZoneIds();

    private TimezoneUtils() {
    }

    public static ZoneId parseOrDefault(String timezone, String fallback) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneId.of(fallback);
        }
        String trimmed = timezone.trim();
        if (!VALID_ZONES.contains(trimmed)) {
            throw new IllegalArgumentException("Invalid IANA timezone: " + trimmed);
        }
        return ZoneId.of(trimmed);
    }

    public static boolean isValid(String timezone) {
        return timezone != null && VALID_ZONES.contains(timezone.trim());
    }
}
