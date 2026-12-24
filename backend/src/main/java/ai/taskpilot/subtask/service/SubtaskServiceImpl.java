package ai.taskpilot.subtask.service;

import ai.taskpilot.exception.ApiException;
import ai.taskpilot.subtask.dto.SubtaskResponse;
import ai.taskpilot.subtask.dto.SubtaskStatusUpdateRequest;
import ai.taskpilot.subtask.entity.Subtask;
import ai.taskpilot.subtask.repository.SubtaskRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubtaskServiceImpl implements SubtaskService {

    private final SubtaskRepository subtaskRepository;

    public SubtaskServiceImpl(SubtaskRepository subtaskRepository) {
        this.subtaskRepository = subtaskRepository;
    }

    @Override
    @Transactional
    public SubtaskResponse updateStatus(UUID userId, UUID subtaskId, SubtaskStatusUpdateRequest request) {
        Subtask subtask = subtaskRepository.findByIdAndUserId(subtaskId, userId)
                .orElseThrow(() -> ApiException.notFound("Subtask not found"));
        subtask.setCompleted(Boolean.TRUE.equals(request.completed()));
        Subtask saved = subtaskRepository.save(subtask);
        return new SubtaskResponse(saved.getId(), saved.getTitle(), saved.isCompleted(), saved.getDisplayOrder());
    }
}
