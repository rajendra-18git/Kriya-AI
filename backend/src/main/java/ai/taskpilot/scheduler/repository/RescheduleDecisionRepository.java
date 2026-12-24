package ai.taskpilot.scheduler.repository;

import ai.taskpilot.scheduler.entity.RescheduleDecision;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RescheduleDecisionRepository extends JpaRepository<RescheduleDecision, UUID> {
    boolean existsByUserIdAndBlockIdAndAction(UUID userId, UUID blockId, String action);
}
