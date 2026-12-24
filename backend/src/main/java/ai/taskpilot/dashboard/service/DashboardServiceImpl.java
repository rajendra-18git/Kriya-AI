package ai.taskpilot.dashboard.service;

import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.dashboard.dto.DashboardResponse;
import ai.taskpilot.dashboard.dto.SuggestionDto;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import ai.taskpilot.scheduler.entity.ScheduleBlock;
import ai.taskpilot.scheduler.entity.ScheduleBlockStatus;
import ai.taskpilot.scheduler.repository.ScheduleBlockRepository;
import ai.taskpilot.task.dto.TaskResponse;
import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import ai.taskpilot.task.mapper.TaskMapper;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ScheduleBlockRepository blockRepository;
    private final TaskMapper taskMapper;
    private final Clock clock;
    private final String defaultTimezone;

    public DashboardServiceImpl(
            UserRepository userRepository,
            TaskRepository taskRepository,
            ScheduleBlockRepository blockRepository,
            TaskMapper taskMapper,
            Clock clock,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.blockRepository = blockRepository;
        this.taskMapper = taskMapper;
        this.clock = clock;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        ZoneId zoneId = TimezoneUtils.parseOrDefault(user.getTimezone(), defaultTimezone);
        Instant nowUtc = Instant.now(clock);
        LocalDate today = nowUtc.atZone(zoneId).toLocalDate();
        Instant dayStart = today.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = today.plusDays(1).atStartOfDay(zoneId).toInstant();

        List<ScheduleBlock> blocks = blockRepository
                .findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, dayStart, dayEnd)
                .stream()
                .filter(b -> b.getStatus() != ScheduleBlockStatus.CANCELLED)
                .toList();

        List<Task> allTasks = taskRepository.findByUserId(userId);
        List<Task> pendingTasks = allTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED)
                .toList();

        int scheduledCount = blocks.size();
        int completedCount = 0;
        int completedMinutes = 0;
        int remainingMinutes = 0;
        Set<UUID> scheduledTaskIds = new HashSet<>();
        List<ScheduleBlockResponse> todayBlockDtos = new ArrayList<>();
        ScheduleBlock firstMissed = null;
        ScheduleBlock nextUpcomingBlock = null;

        for (ScheduleBlock block : blocks) {
            Task task = block.getTask();
            scheduledTaskIds.add(task.getId());
            int dur = (int) Math.max(1, Duration.between(block.getStartTime(), block.getEndTime()).toMinutes());
            boolean done = task.getStatus() == TaskStatus.COMPLETED;
            if (done) {
                completedCount++;
                completedMinutes += dur;
            } else {
                remainingMinutes += dur;
                if (block.getEndTime().isBefore(nowUtc) && firstMissed == null) {
                    firstMissed = block;
                } else if (!block.getEndTime().isBefore(nowUtc) && nextUpcomingBlock == null) {
                    nextUpcomingBlock = block;
                }
            }
            todayBlockDtos.add(new ScheduleBlockResponse(
                    block.getId(),
                    task.getId(),
                    task.getTitle(),
                    task.getPriority(),
                    task.getStatus(),
                    task.getPreferredTimeWindow(),
                    dur,
                    block.getStartTime(),
                    block.getEndTime(),
                    done ? ScheduleBlockStatus.COMPLETED : block.getStatus(),
                    block.getVersion()
            ));
        }

        int pendingScheduledCount = scheduledCount - completedCount;
        int completionPercentage = scheduledCount == 0
                ? 0
                : (int) Math.round((completedCount * 100.0) / scheduledCount);
        int capacity = (int) Math.max(0, Duration.between(user.getWorkingHoursStart(), user.getWorkingHoursEnd()).toMinutes());

        int overdueCount = (int) pendingTasks.stream()
                .filter(t -> taskMapper.isOverdue(t, nowUtc))
                .count();
        int unscheduledCount = (int) pendingTasks.stream()
                .filter(t -> !scheduledTaskIds.contains(t.getId()))
                .filter(t -> t.getPreferredDate() == null || !t.getPreferredDate().isAfter(today))
                .count();

        List<TaskResponse> upcomingDeadlines = pendingTasks.stream()
                .filter(t -> t.getDeadline() != null)
                .sorted(Comparator.comparing(Task::getDeadline))
                .limit(5)
                .map(taskMapper::toResponse)
                .toList();

        List<SuggestionDto> suggestions = buildSuggestions(
                pendingTasks, nowUtc, capacity, completedMinutes + remainingMinutes,
                firstMissed, nextUpcomingBlock, overdueCount
        );

        return new DashboardResponse(
                today, zoneId.getId(), user.getWorkingHoursStart(), user.getWorkingHoursEnd(),
                user.getBreakMinutes(), scheduledCount, completedCount, pendingScheduledCount,
                completionPercentage, completedMinutes, remainingMinutes, capacity,
                overdueCount, unscheduledCount, todayBlockDtos, upcomingDeadlines, suggestions
        );
    }

    private List<SuggestionDto> buildSuggestions(
            List<Task> pendingTasks,
            Instant nowUtc,
            int capacityMinutes,
            int totalPlannedMinutes,
            ScheduleBlock firstMissed,
            ScheduleBlock nextUpcomingBlock,
            int overdueCount
    ) {
        List<SuggestionDto> suggestions = new ArrayList<>();

        if (firstMissed != null) {
            suggestions.add(new SuggestionDto(
                    "MISSED_BLOCK",
                    "Unfinished scheduled task",
                    "\"" + firstMissed.getTask().getTitle() + "\" passed its planned slot. Consider moving it to a later slot.",
                    firstMissed.getTask().getId()
            ));
        }

        if (overdueCount > 0) {
            Task urgent = pendingTasks.stream()
                    .filter(t -> taskMapper.isOverdue(t, nowUtc))
                    .min(Comparator.comparing(Task::getDeadline))
                    .orElse(null);
            if (urgent != null) {
                suggestions.add(new SuggestionDto(
                        "OVERDUE_DEADLINE",
                        "Overdue deadline attention",
                        overdueCount + " task(s) are past their deadline. Prioritize \"" + urgent.getTitle() + "\".",
                        urgent.getId()
                ));
            }
        } else {
            Instant in24h = nowUtc.plus(Duration.ofHours(24));
            pendingTasks.stream()
                    .filter(t -> t.getDeadline() != null && t.getDeadline().isAfter(nowUtc) && t.getDeadline().isBefore(in24h))
                    .min(Comparator.comparing(Task::getDeadline))
                    .ifPresent(soon -> suggestions.add(new SuggestionDto(
                            "APPROACHING_DEADLINE",
                            "Approaching deadline",
                            "\"" + soon.getTitle() + "\" is due within 24 hours.",
                            soon.getId()
                    )));
        }

        if (capacityMinutes > 0 && totalPlannedMinutes > capacityMinutes * 0.9) {
            suggestions.add(new SuggestionDto(
                    "OVERLOADED_SCHEDULE",
                    "Schedule near capacity",
                    "You have " + totalPlannedMinutes + " min planned out of " + capacityMinutes + " min working hours. Leave buffer for breaks.",
                    null
            ));
        }

        if (nextUpcomingBlock != null) {
            suggestions.add(new SuggestionDto(
                    "NEXT_TASK",
                    "Recommended next task",
                    "Focus on \"" + nextUpcomingBlock.getTask().getTitle() + "\" next.",
                    nextUpcomingBlock.getTask().getId()
            ));
        } else {
            pendingTasks.stream()
                    .sorted(Comparator
                            .comparingInt((Task t) -> t.getPriority() == TaskPriority.URGENT ? 0
                                    : t.getPriority() == TaskPriority.HIGH ? 1
                                    : t.getPriority() == TaskPriority.MEDIUM ? 2 : 3)
                            .thenComparingInt(Task::getEstimatedDurationMinutes))
                    .findFirst()
                    .ifPresent(task -> suggestions.add(new SuggestionDto(
                            "NEXT_TASK",
                            "Suitable next task",
                            "Start with \"" + task.getTitle() + "\" (" + task.getEstimatedDurationMinutes() + " min) to build momentum.",
                            task.getId()
                    )));
        }

        return suggestions;
    }
}
