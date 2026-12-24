package ai.taskpilot.briefing.repository;

import ai.taskpilot.briefing.entity.BriefingCache;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BriefingCacheRepository extends JpaRepository<BriefingCache, UUID> {
    Optional<BriefingCache> findByUserIdAndBriefingDateAndLanguageAndModelAndContentHash(
            UUID userId, LocalDate briefingDate, String language, String model, String contentHash);
}
