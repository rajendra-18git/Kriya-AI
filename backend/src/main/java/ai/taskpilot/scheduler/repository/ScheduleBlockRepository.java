package ai.taskpilot.scheduler.repository;

import ai.taskpilot.scheduler.entity.ScheduleBlock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScheduleBlockRepository extends JpaRepository<ScheduleBlock, UUID> {
    List<ScheduleBlock> findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(UUID userId, Instant from, Instant to);
}
