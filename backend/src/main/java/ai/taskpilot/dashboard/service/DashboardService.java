package ai.taskpilot.dashboard.service;

import ai.taskpilot.dashboard.dto.DashboardResponse;
import java.util.UUID;

public interface DashboardService {
    DashboardResponse getDashboard(UUID userId);
}
