package ai.taskpilot.scheduler.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record PlannerResponse(
        LocalDate date,
        String timezone,
        LocalTime workingHoursStart,
        LocalTime workingHoursEnd,
        int breakMinutes,
        int totalCapacityMinutes,
        int plannedMinutes,
        int remainingMinutes,
        List<ScheduleBlockResponse> scheduledBlocks,
        List<UnscheduledTaskDto> unscheduledTasks
) {
}
