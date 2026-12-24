package ai.taskpilot.focus.service;

import ai.taskpilot.focus.dto.FinishFocusRequest;
import ai.taskpilot.focus.dto.FocusRecommendationResponse;
import ai.taskpilot.focus.dto.FocusSessionResponse;
import ai.taskpilot.focus.dto.StartFocusRequest;
import java.util.Optional;
import java.util.UUID;

public interface FocusService {
    Optional<FocusRecommendationResponse> recommend(UUID userId);
    Optional<FocusSessionResponse> getActiveSession(UUID userId);
    FocusSessionResponse start(UUID userId, StartFocusRequest request);
    FocusSessionResponse pause(UUID userId, UUID sessionId);
    FocusSessionResponse resume(UUID userId, UUID sessionId);
    FocusSessionResponse finish(UUID userId, UUID sessionId, FinishFocusRequest request);
}
