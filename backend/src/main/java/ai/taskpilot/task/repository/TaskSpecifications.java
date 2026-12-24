package ai.taskpilot.task.repository;

import ai.taskpilot.task.entity.Task;
import ai.taskpilot.task.entity.TaskPriority;
import ai.taskpilot.task.entity.TaskStatus;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class TaskSpecifications {

    private TaskSpecifications() {
    }

    public static Specification<Task> filter(
            UUID userId,
            String view,
            TaskPriority priority,
            TaskStatus status,
            String search,
            LocalDate todayInUserTz,
            Instant nowUtc
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Predicate titleMatch = cb.like(cb.lower(root.get("title")), pattern);
                Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                predicates.add(cb.or(titleMatch, descMatch));
            }

            if (view != null && !view.isBlank()) {
                switch (view.trim().toUpperCase(Locale.ROOT)) {
                    case "TODAY" -> predicates.add(cb.equal(root.get("preferredDate"), todayInUserTz));
                    case "UPCOMING" -> {
                        predicates.add(cb.greaterThan(root.get("preferredDate"), todayInUserTz));
                        predicates.add(cb.notEqual(root.get("status"), TaskStatus.COMPLETED));
                    }
                    case "COMPLETED" -> predicates.add(cb.equal(root.get("status"), TaskStatus.COMPLETED));
                    case "OVERDUE" -> {
                        predicates.add(cb.isNotNull(root.get("deadline")));
                        predicates.add(cb.lessThan(root.get("deadline"), nowUtc));
                        predicates.add(cb.notEqual(root.get("status"), TaskStatus.COMPLETED));
                    }
                    case "UNSCHEDULED" -> {
                        predicates.add(cb.isNull(root.get("preferredDate")));
                        predicates.add(cb.notEqual(root.get("status"), TaskStatus.COMPLETED));
                    }
                    default -> {
                        // ALL: no additional predicate
                    }
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
