package ai.taskpilot.ai.repository;

import ai.taskpilot.ai.entity.AiOperation;
import ai.taskpilot.ai.entity.AiUsage;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    long countByUserIdAndCreatedAtAfter(UUID userId, Instant since);
    long countByUserIdAndOperation(UUID userId, AiOperation operation);

    @Query("SELECT COALESCE(SUM(u.estimatedCost), 0) FROM AiUsage u WHERE u.user.id = :userId")
    BigDecimal sumEstimatedCostByUserId(@Param("userId") UUID userId);
}
