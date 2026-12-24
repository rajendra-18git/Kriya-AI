package ai.taskpilot.subtask.repository;

import ai.taskpilot.subtask.entity.Subtask;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubtaskRepository extends JpaRepository<Subtask, UUID> {

    @Query("SELECT s FROM Subtask s JOIN s.task t WHERE s.id = :subtaskId AND t.user.id = :userId")
    Optional<Subtask> findByIdAndUserId(@Param("subtaskId") UUID subtaskId, @Param("userId") UUID userId);
}
