package ai.taskpilot.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import ai.taskpilot.scheduler.engine.SchedulingEngine;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SchedulingEngineTest {

    private SchedulingEngine engine;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 26);

    @BeforeEach
    void setUp() {
        engine = new SchedulingEngine();
    }

    private Task task(String title, TaskPriority priority, int minutes, TimeWindow window, Instant deadline, TaskStatus status) {
        Task t = new Task();
        t.setId(UUID.randomUUID());
        t.setTitle(title);
        t.setPriority(priority);
        t.setEstimatedDurationMinutes(minutes);
        t.setPreferredTimeWindow(window);
        t.setDeadline(deadline);
        t.setStatus(status);
        return t;
    }

    @Test
    void excludesCompletedTasksAndRespectsBreaksAndPreferredWindows() {
        Task completed = task("Done task", TaskPriority.URGENT, 60, TimeWindow.MORNING, null, TaskStatus.COMPLETED);
        Task morning = task("Java practice", TaskPriority.MEDIUM, 45, TimeWindow.MORNING, null, TaskStatus.TODO);
        Task evening = task("Complete project", TaskPriority.HIGH, 90, TimeWindow.EVENING, null, TaskStatus.TODO);

        Instant nowBeforeDay = DATE.atTime(7, 0).atZone(IST).toInstant();
        var result = engine.generate(
                DATE, IST, LocalTime.of(9, 0), LocalTime.of(19, 0), 10,
                nowBeforeDay, List.of(completed, morning, evening), List.of()
        );

        assertThat(result.proposedBlocks()).hasSize(2);
        assertThat(result.unscheduledTasks()).isEmpty();
        assertThat(result.proposedBlocks().get(0).taskTitle()).isEqualTo("Java practice");
        assertThat(result.proposedBlocks().get(0).startTime()).isEqualTo(DATE.atTime(9, 0).atZone(IST).toInstant());
        assertThat(result.proposedBlocks().get(1).taskTitle()).isEqualTo("Complete project");
        assertThat(result.proposedBlocks().get(1).startTime()).isEqualTo(DATE.atTime(17, 0).atZone(IST).toInstant());
    }

    @Test
    void prioritizesApproachingDeadlinesBeforePriority() {
        Instant dueSoon = DATE.atTime(12, 0).atZone(IST).toInstant();
        Task lowDueSoon = task("Send invoice", TaskPriority.LOW, 30, TimeWindow.ANY, dueSoon, TaskStatus.TODO);
        Task highNoDeadline = task("Refactor module", TaskPriority.HIGH, 30, TimeWindow.ANY, null, TaskStatus.TODO);

        Instant nowBeforeDay = DATE.atTime(8, 0).atZone(IST).toInstant();
        var result = engine.generate(
                DATE, IST, LocalTime.of(9, 0), LocalTime.of(12, 0), 10,
                nowBeforeDay, List.of(highNoDeadline, lowDueSoon), List.of()
        );

        assertThat(result.proposedBlocks()).hasSize(2);
        assertThat(result.proposedBlocks().get(0).taskTitle()).isEqualTo("Send invoice");
        // Verify 10-minute break between consecutive tasks
        assertThat(Duration.between(
                result.proposedBlocks().get(0).endTime(),
                result.proposedBlocks().get(1).startTime()
        ).toMinutes()).isEqualTo(10);
    }

    @Test
    void reportsUnscheduledTasksWhenWorkingHoursAreInsufficient() {
        Task t1 = task("Task 1", TaskPriority.HIGH, 60, TimeWindow.ANY, null, TaskStatus.TODO);
        Task t2 = task("Task 2", TaskPriority.MEDIUM, 60, TimeWindow.ANY, null, TaskStatus.TODO);

        Instant nowBeforeDay = DATE.atTime(8, 0).atZone(IST).toInstant();
        var result = engine.generate(
                DATE, IST, LocalTime.of(9, 0), LocalTime.of(10, 30), 10,
                nowBeforeDay, List.of(t1, t2), List.of()
        );

        assertThat(result.proposedBlocks()).hasSize(1);
        assertThat(result.unscheduledTasks()).hasSize(1);
        assertThat(result.unscheduledTasks().get(0).taskTitle()).isEqualTo("Task 2");
        assertThat(result.unscheduledTasks().get(0).reason()).contains("Requires 60 min");
    }

    @Test
    void neverSchedulesInThePastWhenPlanningTodayInUserTimezone() {
        Task t1 = task("Evening reading", TaskPriority.MEDIUM, 30, TimeWindow.ANY, null, TaskStatus.TODO);
        // Current local time is 14:02 IST -> rounds up to 14:05 IST
        Instant nowUtc = DATE.atTime(14, 2).atZone(IST).toInstant();

        var result = engine.generate(
                DATE, IST, LocalTime.of(9, 0), LocalTime.of(16, 0), 10,
                nowUtc, List.of(t1), List.of()
        );

        assertThat(result.proposedBlocks()).hasSize(1);
        assertThat(result.proposedBlocks().get(0).startTime()).isEqualTo(DATE.atTime(14, 5).atZone(IST).toInstant());
    }

    @Test
    void preservesExistingConfirmedBlocksAndAvoidsOverlap() {
        Task existingTask = task("Standup", TaskPriority.HIGH, 30, TimeWindow.MORNING, null, TaskStatus.TODO);
        ScheduleBlock existing = new ScheduleBlock();
        existing.setId(UUID.randomUUID());
        existing.setTask(existingTask);
        existing.setStartTime(DATE.atTime(9, 0).atZone(IST).toInstant());
        existing.setEndTime(DATE.atTime(9, 30).atZone(IST).toInstant());
        existing.setStatus(ScheduleBlockStatus.PLANNED);

        Task newTask = task("Coding", TaskPriority.HIGH, 45, TimeWindow.MORNING, null, TaskStatus.TODO);
        Instant nowBeforeDay = DATE.atTime(8, 0).atZone(IST).toInstant();

        var result = engine.generate(
                DATE, IST, LocalTime.of(9, 0), LocalTime.of(12, 0), 10,
                nowBeforeDay, List.of(existingTask, newTask), List.of(existing)
        );

        assertThat(result.proposedBlocks()).hasSize(2);
        assertThat(result.proposedBlocks().get(0).existing()).isTrue();
        // Starts at 09:40 IST (after 09:30 + 10 min break)
        assertThat(result.proposedBlocks().get(1).startTime()).isEqualTo(DATE.atTime(9, 40).atZone(IST).toInstant());
    }
}
