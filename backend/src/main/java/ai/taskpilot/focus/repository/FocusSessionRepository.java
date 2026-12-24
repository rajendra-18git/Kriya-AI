package ai.taskpilot.focus.repository;

import ai.taskpilot.focus.entity.FocusSession;
import ai.taskpilot.focus.entity.FocusSessionStatus;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FocusSessionRepository extends JpaRepository<FocusSession, UUID> {
    Optional<FocusSession> findFirstByUserIdAndStatusInOrderByStartedAtDesc(
            UUID userId, Collection<FocusSessionStatus> statuses);
    Optional<FocusSession> findByIdAndUserId(UUID id, UUID userId);
}
