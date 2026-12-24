package ai.taskpilot.scheduler.service;

import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.scheduler.dto.RescheduleActionRequest;
import ai.taskpilot.scheduler.dto.RescheduleSuggestionDto;
import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import ai.taskpilot.scheduler.engine.SchedulingEngine;
import ai.taskpilot.scheduler.entity.RescheduleDecision;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.RescheduleDecisionRepository;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic smart rescheduling engine.
 * Suggests next available non-overlapping slots for elapsed unfinished blocks,
 * flags deadline conflicts, and never mutates schedules without explicit user approval.
 */
@Service
public class RescheduleServiceImpl implements RescheduleService {

    private final ScheduleBlockRepository blockRepository;
    private final RescheduleDecisionRepository decisionRepository;
    private final UserRepository userRepository;
    private final SchedulingEngine schedulingEngine;
    private final Clock clock;
    private final String defaultTimezone;

    public RescheduleServiceImpl(
            ScheduleBlockRepository blockRepository,
            RescheduleDecisionRepository decisionRepository,
            UserRepository userRepository,
            SchedulingEngine schedulingEngine,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.blockRepository = blockRepository;
        this.decisionRepository = decisionRepository;
        this.userRepository = userRepository;
        this.schedulingEngine = schedulingEngine;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RescheduleSuggestionDto> getSuggestions(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        Instant nowUtc = Instant.now(clock);
        LocalDate today = nowUtc.atZone(zoneId).toLocalDate();
        LocalDate tomorrow = today.plusDays(1);

        // Inspect blocks from past 7 days through today
        Instant windowStart = today.minusDays(7).atStartOfDay(zoneId).toInstant();
        Instant tomorrowEnd = tomorrow.plusDays(1).atStartOfDay(zoneId).toInstant();
        List<ScheduleBlock> userBlocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, windowStart, tomorrowEnd);

        List<ScheduleBlock> elapsedUnfinished = userBlocks.stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED && b.getStatus() != ScheduleBlockStatus.COMPLETED)
                .filter(b -> b.getTask().getStatus() != TaskStatus.COMPLETED)
                .filter(b -> b.getEndTime().isBefore(nowUtc))
                .filter(b -> !decisionRepository.existsByUserIdAndBlockIdAndAction(userId, b.getId(), "REJECT"))
                .toList();

        List<ScheduleBlock> todayActive = userBlocks.stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED)
                .filter(b -> !b.getStartTime().isBefore(today.atStartOfDay(zoneId).toInstant()))
                .filter(b -> b.getStartTime().isBefore(tomorrow.atStartOfDay(zoneId).toInstant()))
                .toList();

        List<ScheduleBlock> tomorrowActive = userBlocks.stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED)
                .filter(b -> !b.getStartTime().isBefore(tomorrow.atStartOfDay(zoneId).toInstant()))
                .toList();

        List<RescheduleSuggestionDto> suggestions = new ArrayList<>();
        List<ScheduleBlock> virtualToday = new ArrayList<>(todayActive);
        List<ScheduleBlock> virtualTomorrow = new ArrayList<>(tomorrowActive);

        for (ScheduleBlock block : elapsedUnfinished) {
            Task task = block.getTask();
            int remainingMin = Math.max(5, task.getRemainingDurationMinutes());

            // Try fitting into today first (excluding the old elapsed block itself)
            List<ScheduleBlock> todayWithoutThis = virtualToday.stream()
                    .filter(b -> !b.getId().equals(block.getId()))
                    .toList();

            var todayPlan = schedulingEngine.generate(
                    today, zoneId, user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                    user.getBreakMinutes(), nowUtc, List.of(task), todayWithoutThis
            );

            var proposed = todayPlan.proposedBlocks().stream()
                    .filter(p -> !p.existing() && p.taskId().equals(task.getId()))
                    .findFirst();

            String reason = "Scheduled slot elapsed while task remained unfinished.";
            if (proposed.isPresent()) {
                var p = proposed.get();
                ScheduleBlock placeholder = copyBlock(block, p.startTime(), p.endTime());
                virtualToday.add(placeholder);
                suggestions.add(toSuggestion(block, task, remainingMin, p.startTime(), p.endTime(), reason));
            } else {
                // Fall back to next day
                var tomorrowPlan = schedulingEngine.generate(
                        tomorrow, zoneId, user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                        user.getBreakMinutes(), nowUtc, List.of(task), virtualTomorrow
                );
                var tomorrowSlot = tomorrowPlan.proposedBlocks().stream()
                        .filter(p -> !p.existing() && p.taskId().equals(task.getId()))
                        .findFirst();
                if (tomorrowSlot.isPresent()) {
                    var p = tomorrowSlot.get();
                    virtualTomorrow.add(copyBlock(block, p.startTime(), p.endTime()));
                    suggestions.add(toSuggestion(
                            block, task, remainingMin, p.startTime(), p.endTime(),
                            "No open slot remained today; moved to the next available slot tomorrow."
                    ));
                }
            }
        }
        return suggestions;
    }

    @Override
    @Transactional
    public ScheduleBlockResponse applyAction(UUID userId, RescheduleActionRequest request) {
        String action = request.action().trim().toUpperCase(Locale.ROOT);
        if (!action.equals("ACCEPT") && !action.equals("EDIT") && !action.equals("REJECT")) {
            throw ApiException.badRequest("action must be ACCEPT, EDIT, or REJECT");
        }

        ScheduleBlock block = blockRepository.findById(request.blockId())
                .filter(b -> b.getUser().getId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("Schedule block not found"));

        User user = block.getUser();
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        Instant prevStart = block.getStartTime();
        Instant prevEnd = block.getEndTime();

        RescheduleDecision decision = new RescheduleDecision();
        decision.setUser(user);
        decision.setBlock(block);
        decision.setTask(block.getTask());
        decision.setAction(action);
        decision.setPreviousStart(prevStart);
        decision.setPreviousEnd(prevEnd);
        decision.setReason(request.reason());

        if (action.equals("REJECT")) {
            decisionRepository.save(decision);
            return toResponse(block);
        }

        if (request.newStartTime() == null || request.newEndTime() == null
                || !request.newEndTime().isAfter(request.newStartTime())) {
            throw ApiException.badRequest("Valid newStartTime and newEndTime are required to reschedule");
        }

        // Revalidate conflicts against user's other confirmed blocks
        LocalDate targetDate = request.newStartTime().atZone(zoneId).toLocalDate();
        Instant dayStart = targetDate.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = targetDate.plusDays(1).atStartOfDay(zoneId).toInstant();
        Instant workStart = targetDate.atTime(user.getWorkingHoursStart()).atZone(zoneId).toInstant();
        Instant workEnd = targetDate.atTime(user.getWorkingHoursEnd()).atZone(zoneId).toInstant();

        if (request.newStartTime().isBefore(workStart) || request.newEndTime().isAfter(workEnd)) {
            throw ApiException.badRequest(
                    "New time slot must be within working hours ("
                            + user.getWorkingHoursStart() + "–" + user.getWorkingHoursEnd() + " " + zoneId + ")"
            );
        }

        List<ScheduleBlock> dayBlocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, dayStart, dayEnd);
        for (ScheduleBlock other : dayBlocks) {
            if (other.getId().equals(block.getId()) || other.getStatus() == ScheduleBlockStatus.CANCELLED) {
                continue;
            }
            boolean overlaps = request.newStartTime().isBefore(other.getEndTime())
                    && request.newEndTime().isAfter(other.getStartTime());
            if (overlaps) {
                throw ApiException.conflict(
                        "Proposed slot overlaps with confirmed task: " + other.getTask().getTitle()
                );
            }
        }

        block.setStartTime(request.newStartTime());
        block.setEndTime(request.newEndTime());
        block.setStatus(ScheduleBlockStatus.PLANNED);
        block.setVersion(block.getVersion() + 1);
        ScheduleBlock saved = blockRepository.save(block);

        decision.setProposedStart(request.newStartTime());
        decision.setProposedEnd(request.newEndTime());
        decisionRepository.save(decision);

        return toResponse(saved);
    }

    private RescheduleSuggestionDto toSuggestion(
            ScheduleBlock block, Task task, int remainingMin,
            Instant proposedStart, Instant proposedEnd, String reason
    ) {
        boolean conflict = task.getDeadline() != null && proposedEnd.isAfter(task.getDeadline());
        String warning = conflict
                ? "Proposed finish time exceeds the task deadline."
                : null;
        return new RescheduleSuggestionDto(
                block.getId(),
                task.getId(),
                task.getTitle(),
                task.getPriority(),
                remainingMin,
                block.getStartTime(),
                block.getEndTime(),
                proposedStart,
                proposedEnd,
                task.getDeadline(),
                conflict,
                warning,
                reason
        );
    }

    private ScheduleBlock copyBlock(ScheduleBlock orig, Instant start, Instant end) {
        ScheduleBlock copy = new ScheduleBlock();
        copy.setId(UUID.randomUUID());
        copy.setTask(orig.getTask());
        copy.setStartTime(start);
        copy.setEndTime(end);
        copy.setStatus(ScheduleBlockStatus.PLANNED);
        return copy;
    }

    private ScheduleBlockResponse toResponse(ScheduleBlock block) {
        Task t = block.getTask();
        int dur = (int) Math.max(1, Duration.between(block.getStartTime(), block.getEndTime()).toMinutes());
        return new ScheduleBlockResponse(
                block.getId(), t.getId(), t.getTitle(), t.getPriority(), t.getStatus(),
                t.getPreferredTimeWindow(), dur, block.getStartTime(), block.getEndTime(),
                block.getStatus(), block.getVersion()
        );
    }
}
