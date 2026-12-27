package ai.taskpilot.agent.repository;

import ai.taskpilot.agent.entity.AgentExecution;
import ai.taskpilot.agent.entity.ExecutionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentExecutionRepository extends JpaRepository<AgentExecution, UUID> {

    Optional<AgentExecution> findByIdAndUserId(UUID id, UUID userId);

    Page<AgentExecution> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<AgentExecution> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, ExecutionStatus status);

    Optional<AgentExecution> findFirstByUserIdAndDedupKeyAndStatusInAndCreatedAtAfterOrderByCreatedAtDesc(
            UUID userId,
            String dedupKey,
            List<ExecutionStatus> statuses,
            Instant after
    );

    long countByUserIdAndStatus(UUID userId, ExecutionStatus status);
}
