package ai.taskpilot.user.service;

import ai.taskpilot.user.dto.SettingsUpdateRequest;
import ai.taskpilot.user.dto.UserResponse;
import java.util.UUID;

public interface UserSettingsService {
    UserResponse getSettings(UUID userId);
    UserResponse updateSettings(UUID userId, SettingsUpdateRequest request);
}
