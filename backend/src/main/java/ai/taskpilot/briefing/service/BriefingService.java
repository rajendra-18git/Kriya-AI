package ai.taskpilot.briefing.service;

import ai.taskpilot.briefing.dto.BriefingRequest;
import ai.taskpilot.briefing.dto.BriefingResponse;
import java.util.UUID;

public interface BriefingService {
    BriefingResponse getWrittenBriefing(UUID userId, BriefingRequest request);
    BriefingResponse getAudioBriefing(UUID userId, BriefingRequest request);
}
