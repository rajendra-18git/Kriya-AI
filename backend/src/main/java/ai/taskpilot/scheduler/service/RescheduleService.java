package ai.taskpilot.scheduler.service;

import ai.taskpilot.scheduler.dto.RescheduleActionRequest;
import ai.taskpilot.scheduler.dto.RescheduleSuggestionDto;
import ai.taskpilot.scheduler.dto.ScheduleBlockResponse;
import java.util.List;
import java.util.UUID;

public interface RescheduleService {
    List<RescheduleSuggestionDto> getSuggestions(UUID userId);
    ScheduleBlockResponse applyAction(UUID userId, RescheduleActionRequest request);
}
