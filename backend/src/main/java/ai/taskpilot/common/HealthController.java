package ai.taskpilot.common;

import ai.taskpilot.config.SarvamProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
@Tag(name = "Health", description = "Service and dependency health status")
public class HealthController {

    private final DataSource dataSource;
    private final SarvamProperties sarvamProperties;
    private final Clock clock;

    public HealthController(DataSource dataSource, SarvamProperties sarvamProperties, Clock clock) {
        this.dataSource = dataSource;
        this.sarvamProperties = sarvamProperties;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Check API, database, and Sarvam configuration status")
    public ResponseEntity<Map<String, Object>> health() {
        String dbStatus = "UP";
        try (var conn = dataSource.getConnection()) {
            if (!conn.isValid(2)) {
                dbStatus = "DOWN";
            }
        } catch (Exception ex) {
            dbStatus = "DOWN";
        }
        return ResponseEntity.ok(Map.of(
                "status", "UP".equals(dbStatus) ? "UP" : "DEGRADED",
                "database", dbStatus,
                "sarvamConfigured", sarvamProperties.isConfigured(),
                "timestamp", Instant.now(clock)
        ));
    }
}
