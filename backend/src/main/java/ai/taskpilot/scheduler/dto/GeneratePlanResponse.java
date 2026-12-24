package ai.taskpilot.scheduler.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record GeneratePlanResponse(
        LocalDate date,
        String timezone,
        LocalTime workingHoursStart,
        LocalTime workingHoursEnd,
        int breakMinutes,
        int totalCapacityMinutes,
        int totalPlannedMinutes,
        int remainingMinutes,
        List<ProposedBlockDto> proposedBlocks,
        List<UnscheduledTaskDto> unscheduledTasks
) {
}
