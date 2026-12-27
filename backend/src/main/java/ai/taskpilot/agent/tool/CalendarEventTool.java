package ai.taskpilot.agent.tool;

import ai.taskpilot.agent.dto.ActionRequest;
import ai.taskpilot.agent.dto.ActionResult;
import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Deterministic Java tool that creates standards-compliant RFC 5545 (.ics)
 * calendar files with Unicode support, proper text escaping, unique UIDs,
 * and optional VALARM reminders. Uses ZERO Sarvam AI credits.
 */
@Component
public class CalendarEventTool implements ActionTool {

    private static final DateTimeFormatter ICS_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    @Override
    public ActionType getActionType() {
        return ActionType.CREATE_CALENDAR_EVENT;
    }

    @Override
    public ToolDefinitionResponse getToolDefinition() {
        return new ToolDefinitionResponse(
                ActionType.CREATE_CALENDAR_EVENT,
                "Calendar Action Agent",
                "Deterministically generates downloadable RFC 5545 (.ics) calendar events for Google Calendar, Outlook, or Apple Calendar.",
                true,
                false,
                List.of("title", "startTime"),
                List.of("date", "endTime", "durationMinutes", "description", "timezone", "reminderMinutes"),
                "text/calendar"
        );
    }

    @Override
    public List<String> findMissingFields(String requestText, Map<String, Object> parameters) {
        List<String> missing = new ArrayList<>();
        if (isBlank(param(parameters, "title")) && isBlank(requestText)) {
            missing.add("title (name of the calendar event)");
        }
        if (isBlank(param(parameters, "startTime"))) {
            missing.add("startTime (HH:mm with date YYYY-MM-DD, or ISO-8601 timestamp)");
        }
        return missing;
    }

    @Override
    public ActionResult execute(ActionRequest request) {
        Map<String, Object> params = request.parameters() != null ? request.parameters() : Map.of();
        String title = defaultIfBlank(param(params, "title"), defaultIfBlank(request.requestText(), ""));
        String description = param(params, "description");
        ZoneId zoneId = TimezoneUtils.parseOrDefault(
                defaultIfBlank(param(params, "timezone"), request.timezone()),
                "Asia/Kolkata"
        );

        Instant startInstant = parseStart(param(params, "date"), param(params, "startTime"), zoneId);
        Instant endInstant = parseEnd(param(params, "date"), param(params, "endTime"), param(params, "durationMinutes"), startInstant, zoneId);
        if (!endInstant.isAfter(startInstant)) {
            throw ApiException.badRequest("Calendar event endTime must be after startTime.");
        }

        Integer reminderMinutes = parseOptionalInt(param(params, "reminderMinutes"));
        if (reminderMinutes != null && (reminderMinutes < 0 || reminderMinutes > 10_080)) {
            throw ApiException.badRequest("reminderMinutes must be between 0 and 10080.");
        }

        String uid = UUID.randomUUID() + "@kriya.ai";
        String ics = buildCalendarFile(List.of(new CalendarEventEntry(uid, title, description, startInstant, endInstant, reminderMinutes)));

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("uid", uid);
        output.put("title", title);
        output.put("description", description);
        output.put("startTime", startInstant.toString());
        output.put("endTime", endInstant.toString());
        output.put("timezone", zoneId.getId());
        output.put("reminderMinutes", reminderMinutes);
        output.put("icsContent", ics);
        output.put("syncedExternally", false);
        output.put("markdown", "### Calendar Event Ready (.ics)\n\n- **Title:** " + title
                + "\n- **Start:** " + startInstant.atZone(zoneId)
                + "\n- **End:** " + endInstant.atZone(zoneId)
                + "\n- **Timezone:** " + zoneId.getId()
                + (reminderMinutes != null ? "\n- **Reminder:** " + reminderMinutes + " min before" : "")
                + "\n\n_Download the `.ics` file to import into Google Calendar, Outlook, or Apple Calendar._");

        return new ActionResult(output, "deterministic-java", 0, 0, true);
    }

    @Override
    public DownloadPayload formatForDownload(Map<String, Object> outputContent, String baseId) {
        String ics = outputContent != null && outputContent.get("icsContent") != null
                ? String.valueOf(outputContent.get("icsContent"))
                : "";
        return new DownloadPayload(
                "kriya-event-" + baseId.substring(0, Math.min(8, baseId.length())) + ".ics",
                "text/calendar; charset=UTF-8",
                ics.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String buildCalendarFile(List<CalendarEventEntry> events) {
        String nowStamp = ICS_UTC.format(Instant.now().atZone(ZoneOffset.UTC));
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//Kriya AI//Action Agent//EN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");

        for (CalendarEventEntry e : events) {
            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:").append(e.uid()).append("\r\n");
            sb.append("DTSTAMP:").append(nowStamp).append("\r\n");
            sb.append("DTSTART:").append(ICS_UTC.format(e.start().atZone(ZoneOffset.UTC))).append("\r\n");
            sb.append("DTEND:").append(ICS_UTC.format(e.end().atZone(ZoneOffset.UTC))).append("\r\n");
            sb.append("SUMMARY:").append(escapeIcs(e.title())).append("\r\n");
            if (e.description() != null && !e.description().isBlank()) {
                sb.append("DESCRIPTION:").append(escapeIcs(e.description())).append("\r\n");
            }
            if (e.reminderMinutes() != null && e.reminderMinutes() >= 0) {
                sb.append("BEGIN:VALARM\r\n");
                sb.append("ACTION:DISPLAY\r\n");
                sb.append("DESCRIPTION:Reminder: ").append(escapeIcs(e.title())).append("\r\n");
                sb.append("TRIGGER:-PT").append(e.reminderMinutes()).append("M\r\n");
                sb.append("END:VALARM\r\n");
            }
            sb.append("END:VEVENT\r\n");
        }
        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    static String escapeIcs(String text) {
        if (text == null) return "";
        return text
                .replace("\\", "\\\\")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n")
                .replace(";", "\\;")
                .replace(",", "\\,");
    }

    private Instant parseStart(String dateStr, String startStr, ZoneId zoneId) {
        try {
            if (startStr.contains("T")) {
                return parseIsoInstant(startStr);
            }
            LocalDate date = isBlank(dateStr) ? LocalDate.now(zoneId) : LocalDate.parse(dateStr);
            LocalTime time = LocalTime.parse(startStr.length() == 5 ? startStr + ":00" : startStr);
            return ZonedDateTime.of(date, time, zoneId).toInstant();
        } catch (Exception ex) {
            throw ApiException.badRequest("Invalid calendar startTime/date: " + startStr);
        }
    }

    private Instant parseEnd(String dateStr, String endStr, String durStr, Instant start, ZoneId zoneId) {
        if (!isBlank(endStr)) {
            try {
                if (endStr.contains("T")) {
                    return parseIsoInstant(endStr);
                }
                LocalDate date = isBlank(dateStr) ? start.atZone(zoneId).toLocalDate() : LocalDate.parse(dateStr);
                LocalTime time = LocalTime.parse(endStr.length() == 5 ? endStr + ":00" : endStr);
                return ZonedDateTime.of(date, time, zoneId).toInstant();
            } catch (Exception ex) {
                throw ApiException.badRequest("Invalid calendar endTime: " + endStr);
            }
        }
        Integer dur = parseOptionalInt(durStr);
        int minutes = (dur != null && dur > 0) ? Math.min(dur, 1440) : 60;
        return start.plusSeconds(minutes * 60L);
    }

    private Instant parseIsoInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (Exception ex) {
            return OffsetDateTime.parse(value).toInstant();
        }
    }

    private Integer parseOptionalInt(String raw) {
        if (isBlank(raw)) return null;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String param(Map<String, Object> map, String key) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return "";
        return String.valueOf(map.get(key)).trim();
    }

    private boolean isBlank(String v) {
        return v == null || v.isBlank();
    }

    private String defaultIfBlank(String v, String fallback) {
        return isBlank(v) ? fallback : v.trim();
    }

    public record CalendarEventEntry(
            String uid,
            String title,
            String description,
            Instant start,
            Instant end,
            Integer reminderMinutes
    ) {
    }
}
