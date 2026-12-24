package ai.taskpilot.task.repository;

import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {
    Optional<Task> findByIdAndUserId(UUID id, UUID userId);
    boolean existsByIdAndUserId(UUID id, UUID userId);
    List<Task> findByUserId(UUID userId);
    List<Task> findByUserIdAndStatusNot(UUID userId, TaskStatus status);
}
