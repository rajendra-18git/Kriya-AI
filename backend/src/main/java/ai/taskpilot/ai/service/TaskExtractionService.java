package ai.taskpilot.ai.service;

import ai.taskpilot.ai.dto.ExtractTasksRequest;
import ai.taskpilot.ai.dto.ExtractTasksResponse;
import java.util.UUID;

public interface TaskExtractionService {
    ExtractTasksResponse extractTasks(UUID userId, String userTimezone, ExtractTasksRequest request);
}
