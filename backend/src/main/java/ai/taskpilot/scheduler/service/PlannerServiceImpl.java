package ai.taskpilot.scheduler.service;

import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.scheduler.dto.ConfirmBlockItem;
import ai.taskpilot.scheduler.dto.ConfirmPlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanRequest;
import ai.taskpilot.scheduler.dto.GeneratePlanResponse;
import ai.taskpilot.scheduler.dto.PlannerResponse;
import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import ai.taskpilot.scheduler.dto.UnscheduledTaskDto;
import ai.taskpilot.scheduler.engine.SchedulingEngine;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.repository.TaskRepository;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlannerServiceImpl implements PlannerService {

    private final ScheduleBlockRepository blockRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final SchedulingEngine schedulingEngine;
    private final Clock clock;
    private final String defaultTimezone;

    public PlannerServiceImpl(
            ScheduleBlockRepository blockRepository,
            TaskRepository taskRepository,
            UserRepository userRepository,
            SchedulingEngine schedulingEngine,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.blockRepository = blockRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.schedulingEngine = schedulingEngine;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional(readOnly = true)
    public PlannerResponse getPlan(UUID userId, LocalDate date) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        Instant dayStartUtc = date.atStartOfDay(zoneId).toInstant();
        Instant dayEndUtc = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        List<ScheduleBlock> blocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, dayStartUtc, dayEndUtc)
                .stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED)
                .toList();

        Set<UUID> scheduledTaskIds = new HashSet<>();
        int plannedMinutes = 0;
        List<ScheduleBlockResponse> blockResponses = new ArrayList<>();
        for (ScheduleBlock b : blocks) {
            scheduledTaskIds.add(b.getTask().getId());
            int dur = (int) Math.max(1, Duration.between(b.getStartTime(), b.getEndTime()).toMinutes());
            plannedMinutes += dur;
            blockResponses.add(toResponse(b, dur));
        }

        List<UnscheduledTaskDto> unscheduled = taskRepository.findByUserIdAndStatusNot(userId, TaskStatus.COMPLETED)
                .stream()
                .filter(t -> t.getPreferredDate() == null || t.getPreferredDate().equals(date))
                .filter(t -> !scheduledTaskIds.contains(t.getId()))
                .map(t -> new UnscheduledTaskDto(
                        t.getId(), t.getTitle(), t.getPriority(), t.getEstimatedDurationMinutes(),
                        "Not yet placed in the schedule"
                ))
                .toList();

        int capacity = (int) Math.max(0, Duration.between(user.getWorkingHoursStart(), user.getWorkingHoursEnd()).toMinutes());
        int remaining = Math.max(0, capacity - plannedMinutes);

        return new PlannerResponse(
                date, zoneId.getId(), user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                user.getBreakMinutes(), capacity, plannedMinutes, remaining, blockResponses, unscheduled
        );
    }

    @Override
    @Transactional(readOnly = true)
    public GeneratePlanResponse generateProposal(UUID userId, GeneratePlanRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request.date();
        Instant dayStartUtc = date.atStartOfDay(zoneId).toInstant();
        Instant dayEndUtc = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        boolean replaceExisting = Boolean.TRUE.equals(request.replaceExisting());
        List<ScheduleBlock> existing = replaceExisting
                ? List.of()
                : blockRepository.findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, dayStartUtc, dayEndUtc);

        List<Task> allPending = taskRepository.findByUserIdAndStatusNot(userId, TaskStatus.COMPLETED);
        List<Task> candidates;
        if (request.includeTaskIds() != null && !request.includeTaskIds().isEmpty()) {
            Set<UUID> filter = new HashSet<>(request.includeTaskIds());
            candidates = allPending.stream().filter(t -> filter.contains(t.getId())).toList();
        } else {
            candidates = allPending.stream()
                    .filter(t -> t.getPreferredDate() == null || !t.getPreferredDate().isAfter(date))
                    .toList();
        }

        SchedulingEngine.PlanOutput output = schedulingEngine.generate(
                date, zoneId, user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                user.getBreakMinutes(), Instant.now(clock), candidates, existing
        );

        return new GeneratePlanResponse(
                date, zoneId.getId(), user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                user.getBreakMinutes(), output.totalCapacityMinutes(),
                output.totalPlannedMinutes(), output.remainingMinutes(),
                output.proposedBlocks(), output.unscheduledTasks()
        );
    }

    @Override
    @Transactional
    public PlannerResponse confirmPlan(UUID userId, ConfirmPlanRequest request) {
        User user = getUser(userId);
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        LocalDate date = request.date();
        Instant dayStartUtc = date.atStartOfDay(zoneId).toInstant();
        Instant dayEndUtc = date.plusDays(1).atStartOfDay(zoneId).toInstant();
        Instant workStartUtc = date.atTime(user.getWorkingHoursStart()).atZone(zoneId).toInstant();
        Instant workEndUtc = date.atTime(user.getWorkingHoursEnd()).atZone(zoneId).toInstant();

        List<ConfirmBlockItem> sortedItems = request.blocks().stream()
                .sorted(Comparator.comparing(ConfirmBlockItem::startTime))
                .toList();

        // Validate blocks: valid range, inside working hours, no overlaps, task owned by user
        Instant prevEnd = null;
        Map<UUID, Task> taskMap = new HashMap<>();
        for (ConfirmBlockItem item : sortedItems) {
            if (!item.endTime().isAfter(item.startTime())) {
                throw ApiException.badRequest("Block endTime must be after startTime");
            }
            if (item.startTime().isBefore(workStartUtc) || item.endTime().isAfter(workEndUtc)) {
                throw ApiException.badRequest(
                        "Scheduled block must stay within working hours ("
                                + user.getWorkingHoursStart() + "–" + user.getWorkingHoursEnd() + " " + zoneId + ")"
                );
            }
            if (prevEnd != null && item.startTime().isBefore(prevEnd)) {
                throw ApiException.conflict("Proposed schedule contains overlapping time blocks");
            }
            prevEnd = item.endTime();

            Task task = taskRepository.findByIdAndUserId(item.taskId(), userId)
                    .orElseThrow(() -> ApiException.notFound("Task not found: " + item.taskId()));
            if (task.getStatus() == TaskStatus.COMPLETED) {
                throw ApiException.badRequest("Cannot schedule a completed task: " + task.getTitle());
            }
            taskMap.put(item.taskId(), task);
        }

        List<ScheduleBlock> existingDayBlocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, dayStartUtc, dayEndUtc);

        if (Boolean.TRUE.equals(request.replaceExisting())) {
            blockRepository.deleteAll(existingDayBlocks);
        } else {
            // Revalidate against existing confirmed blocks for overlaps
            for (ConfirmBlockItem item : sortedItems) {
                for (ScheduleBlock existing : existingDayBlocks) {
                    if (existing.getStatus() == ScheduleBlockStatus.CANCELLED) {
                        continue;
                    }
                    if (existing.getTask().getId().equals(item.taskId())
                            && existing.getStartTime().equals(item.startTime())
                            && existing.getEndTime().equals(item.endTime())) {
                        continue; // identical existing block preserved
                    }
                    boolean overlaps = item.startTime().isBefore(existing.getEndTime())
                            && item.endTime().isAfter(existing.getStartTime());
                    if (overlaps) {
                        throw ApiException.conflict(
                                "Time block conflicts with an existing scheduled task: " + existing.getTask().getTitle()
                        );
                    }
                }
            }
        }

        // Persist new/replacement blocks
        List<ScheduleBlock> toSave = new ArrayList<>();
        for (ConfirmBlockItem item : sortedItems) {
            boolean alreadyExact = !Boolean.TRUE.equals(request.replaceExisting()) && existingDayBlocks.stream()
                    .anyMatch(e -> e.getStatus() != ScheduleBlockStatus.CANCELLED
                            && e.getTask().getId().equals(item.taskId())
                            && e.getStartTime().equals(item.startTime())
                            && e.getEndTime().equals(item.endTime()));
            if (alreadyExact) {
                continue;
            }
            ScheduleBlock block = new ScheduleBlock();
            block.setUser(user);
            block.setTask(taskMap.get(item.taskId()));
            block.setStartTime(item.startTime());
            block.setEndTime(item.endTime());
            block.setStatus(ScheduleBlockStatus.PLANNED);
            block.setVersion(1);
            toSave.add(block);
        }
        if (!toSave.isEmpty()) {
            blockRepository.saveAll(toSave);
        }

        return getPlan(userId, date);
    }

    private ScheduleBlockResponse toResponse(ScheduleBlock block, int durationMinutes) {
        Task task = block.getTask();
        ScheduleBlockStatus effectiveStatus = task.getStatus() == TaskStatus.COMPLETED
                ? ScheduleBlockStatus.COMPLETED
                : block.getStatus();
        return new ScheduleBlockResponse(
                block.getId(),
                task.getId(),
                task.getTitle(),
                task.getPriority(),
                task.getStatus(),
                task.getPreferredTimeWindow(),
                durationMinutes,
                block.getStartTime(),
                block.getEndTime(),
                effectiveStatus,
                block.getVersion()
        );
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
