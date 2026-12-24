package ai.taskpilot.dashboard.dto;

import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import ai.taskpilot.task.dto.TaskResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record DashboardResponse(
        LocalDate date,
        String timezone,
        LocalTime workingHoursStart,
        LocalTime workingHoursEnd,
        int breakMinutes,
        int scheduledTasksToday,
        int completedScheduledTasks,
        int pendingScheduledTasks,
        int completionPercentage,
        int completedDurationMinutes,
        int remainingDurationMinutes,
        int totalCapacityMinutes,
        int overdueCount,
        int unscheduledCount,
        List<ScheduleBlockResponse> todayBlocks,
        List<TaskResponse> upcomingDeadlines,
        List<SuggestionDto> suggestions
) {
}
