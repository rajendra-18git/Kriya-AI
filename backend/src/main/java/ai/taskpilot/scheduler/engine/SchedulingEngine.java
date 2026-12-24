package ai.taskpilot.scheduler.engine;

import ai.taskpilot.scheduler.dto.ProposedBlockDto;
import ai.taskpilot.scheduler.dto.UnscheduledTaskDto;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.entity.TimeWindow;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Pure deterministic Java scheduling engine. Makes zero AI API calls.
 * Respects working hours, preferred windows, deadlines, priorities, breaks,
 * existing confirmed blocks, and prevents overlaps or past-time placement.
 */
@Component
public class SchedulingEngine {

    public record PlanOutput(
            int totalCapacityMinutes,
            int totalPlannedMinutes,
            int remainingMinutes,
            List<ProposedBlockDto> proposedBlocks,
            List<UnscheduledTaskDto> unscheduledTasks
    ) {}

    private record TimeSlot(Instant start, Instant end) {
        long minutes() {
            return Duration.between(start, end).toMinutes();
        }
    }

    public PlanOutput generate(
            LocalDate date,
            ZoneId zoneId,
            LocalTime workStart,
            LocalTime workEnd,
            int breakMinutes,
            Instant nowUtc,
            List<Task> candidateTasks,
            List<ScheduleBlock> existingBlocks
    ) {
        Instant dayStart = date.atTime(workStart).atZone(zoneId).toInstant();
        Instant dayEnd = date.atTime(workEnd).atZone(zoneId).toInstant();
        int totalCapacityMinutes = (int) Math.max(0, Duration.between(dayStart, dayEnd).toMinutes());

        // Never schedule earlier than current time (rounded up to next 5 min) when planning today
        Instant effectiveStart = dayStart;
        LocalDate todayInZone = nowUtc.atZone(zoneId).toLocalDate();
        if (date.equals(todayInZone)) {
            Instant roundedNow = roundUpToFiveMinutes(nowUtc);
            if (roundedNow.isAfter(effectiveStart)) {
                effectiveStart = roundedNow;
            }
        } else if (date.isBefore(todayInZone)) {
            effectiveStart = dayEnd;
        }

        // Preserve existing non-cancelled blocks
        List<ScheduleBlock> activeExisting = existingBlocks.stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED)
                .sorted(Comparator.comparing(ScheduleBlock::getStartTime))
                .toList();

        Set<UUID> alreadyScheduledTaskIds = new HashSet<>();
        List<ProposedBlockDto> proposed = new ArrayList<>();
        List<TimeSlot> occupied = new ArrayList<>();

        int existingMinutes = 0;
        for (ScheduleBlock block : activeExisting) {
            alreadyScheduledTaskIds.add(block.getTask().getId());
            occupied.add(new TimeSlot(block.getStartTime(), block.getEndTime()));
            int dur = (int) Math.max(1, Duration.between(block.getStartTime(), block.getEndTime()).toMinutes());
            existingMinutes += dur;
            proposed.add(new ProposedBlockDto(
                    block.getTask().getId(),
                    block.getTask().getTitle(),
                    block.getTask().getPriority(),
                    block.getTask().getPreferredTimeWindow(),
                    dur,
                    block.getStartTime(),
                    block.getEndTime(),
                    block.getTask().getDeadline(),
                    true
            ));
        }

        // Filter out completed and already scheduled tasks, then sort deterministically:
        // 1) Approaching deadlines first (null deadlines after explicit deadlines)
        // 2) Urgency / Priority (URGENT -> HIGH -> MEDIUM -> LOW)
        // 3) Shorter tasks slightly favored on tie to reduce procrastination
        List<Task> eligible = candidateTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED)
                .filter(t -> !alreadyScheduledTaskIds.contains(t.getId()))
                .sorted(Comparator
                        .comparing((Task t) -> t.getDeadline() == null ? 1 : 0)
                        .thenComparing(t -> t.getDeadline() != null ? t.getDeadline() : Instant.MAX)
                        .thenComparingInt(t -> -priorityWeight(t.getPriority()))
                        .thenComparingInt(Task::getEstimatedDurationMinutes)
                        .thenComparing(Task::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<UnscheduledTaskDto> unscheduled = new ArrayList<>();
        int newlyPlannedMinutes = 0;
        int safeBreak = Math.max(0, breakMinutes);

        for (Task task : eligible) {
            int duration = Math.max(5, task.getEstimatedDurationMinutes());
            if (!effectiveStart.isBefore(dayEnd)) {
                unscheduled.add(new UnscheduledTaskDto(
                        task.getId(), task.getTitle(), task.getPriority(), duration,
                        date.isBefore(todayInZone)
                                ? "Cannot schedule tasks in the past"
                                : "No remaining working hours left for " + date
                ));
                continue;
            }

            List<TimeSlot> freeSlots = computeFreeSlots(effectiveStart, dayEnd, occupied, safeBreak);
            TimeSlot chosen = pickSlotForTask(freeSlots, task, duration, date, zoneId);

            if (chosen == null) {
                long largestFree = freeSlots.stream().mapToLong(TimeSlot::minutes).max().orElse(0);
                String reason = largestFree == 0
                        ? "No available time left within working hours"
                        : "Requires " + duration + " min; largest open slot is " + largestFree + " min";
                unscheduled.add(new UnscheduledTaskDto(
                        task.getId(), task.getTitle(), task.getPriority(), duration, reason
                ));
                continue;
            }

            Instant blockStart = chosen.start();
            Instant blockEnd = blockStart.plus(Duration.ofMinutes(duration));
            occupied.add(new TimeSlot(blockStart, blockEnd));
            occupied.sort(Comparator.comparing(TimeSlot::start));
            newlyPlannedMinutes += duration;

            proposed.add(new ProposedBlockDto(
                    task.getId(),
                    task.getTitle(),
                    task.getPriority(),
                    task.getPreferredTimeWindow(),
                    duration,
                    blockStart,
                    blockEnd,
                    task.getDeadline(),
                    false
            ));
        }

        proposed.sort(Comparator.comparing(ProposedBlockDto::startTime));
        int totalPlanned = existingMinutes + newlyPlannedMinutes;
        int remaining = Math.max(0, totalCapacityMinutes - totalPlanned);
        return new PlanOutput(totalCapacityMinutes, totalPlanned, remaining, proposed, unscheduled);
    }

    private List<TimeSlot> computeFreeSlots(Instant rangeStart, Instant rangeEnd, List<TimeSlot> occupied, int breakMinutes) {
        List<TimeSlot> sorted = occupied.stream()
                .filter(s -> s.end().isAfter(rangeStart) && s.start().isBefore(rangeEnd))
                .sorted(Comparator.comparing(TimeSlot::start))
                .toList();

        List<TimeSlot> free = new ArrayList<>();
        Instant cursor = rangeStart;

        for (TimeSlot busy : sorted) {
            Instant bufferedStart = busy.start().minus(Duration.ofMinutes(breakMinutes));
            if (cursor.isBefore(bufferedStart)) {
                free.add(new TimeSlot(cursor, bufferedStart));
            }
            Instant afterBusy = busy.end().plus(Duration.ofMinutes(breakMinutes));
            if (afterBusy.isAfter(cursor)) {
                cursor = afterBusy;
            }
        }

        if (cursor.isBefore(rangeEnd)) {
            free.add(new TimeSlot(cursor, rangeEnd));
        }
        return free;
    }

    private TimeSlot pickSlotForTask(List<TimeSlot> freeSlots, Task task, int durationMinutes, LocalDate date, ZoneId zoneId) {
        TimeWindow pref = task.getPreferredTimeWindow() != null ? task.getPreferredTimeWindow() : TimeWindow.ANY;
        if (pref != TimeWindow.ANY) {
            TimeSlot windowBounds = windowBounds(date, zoneId, pref);
            for (TimeSlot slot : freeSlots) {
                Instant clampedStart = slot.start().isAfter(windowBounds.start()) ? slot.start() : windowBounds.start();
                Instant clampedEnd = slot.end().isBefore(windowBounds.end()) ? slot.end() : windowBounds.end();
                if (Duration.between(clampedStart, clampedEnd).toMinutes() >= durationMinutes) {
                    return new TimeSlot(clampedStart, clampedStart.plus(Duration.ofMinutes(durationMinutes)));
                }
            }
        }

        // Fallback: earliest free slot that fits
        for (TimeSlot slot : freeSlots) {
            if (slot.minutes() >= durationMinutes) {
                return new TimeSlot(slot.start(), slot.start().plus(Duration.ofMinutes(durationMinutes)));
            }
        }
        return null;
    }

    private TimeSlot windowBounds(LocalDate date, ZoneId zoneId, TimeWindow window) {
        return switch (window) {
            case MORNING -> new TimeSlot(
                    date.atTime(5, 0).atZone(zoneId).toInstant(),
                    date.atTime(12, 0).atZone(zoneId).toInstant()
            );
            case AFTERNOON -> new TimeSlot(
                    date.atTime(12, 0).atZone(zoneId).toInstant(),
                    date.atTime(17, 0).atZone(zoneId).toInstant()
            );
            case EVENING -> new TimeSlot(
                    date.atTime(17, 0).atZone(zoneId).toInstant(),
                    date.atTime(23, 0).atZone(zoneId).toInstant()
            );
            case ANY -> new TimeSlot(
                    date.atStartOfDay(zoneId).toInstant(),
                    date.plusDays(1).atStartOfDay(zoneId).toInstant()
            );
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

    private Instant roundUpToFiveMinutes(Instant instant) {
        long epochSeconds = instant.getEpochSecond();
        long fiveMin = 300L;
        long rem = epochSeconds % fiveMin;
        if (rem == 0 && instant.getNano() == 0) {
            return instant;
        }
        return Instant.ofEpochSecond(epochSeconds - rem + fiveMin);
    }
}
