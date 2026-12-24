package ai.taskpilot.subtask.service;

import ai.taskpilot.subtask.dto.SubtaskResponse;
import ai.taskpilot.subtask.dto.SubtaskStatusUpdateRequest;
import java.util.UUID;

public interface SubtaskService {
    SubtaskResponse updateStatus(UUID userId, UUID subtaskId, SubtaskStatusUpdateRequest request);
}
