package ai.taskpilot.user.service;

import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.user.dto.SettingsUpdateRequest;
import ai.taskpilot.user.dto.UserResponse;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.mapper.UserMapper;
import ai.taskpilot.user.repository.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserSettingsServiceImpl implements UserSettingsService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserSettingsServiceImpl(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getSettings(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateSettings(UUID userId, SettingsUpdateRequest request) {
        if (!TimezoneUtils.isValid(request.timezone())) {
            throw ApiException.badRequest("Invalid IANA timezone: " + request.timezone());
        }
        String lang = request.preferredLanguage().trim();
        if (!lang.equals("en-IN") && !lang.equals("te-IN")) {
            throw ApiException.badRequest("preferredLanguage must be 'en-IN' or 'te-IN'");
        }
        if (!request.workingHoursEnd().isAfter(request.workingHoursStart())) {
            throw ApiException.badRequest("Working hours end must be after start time");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        user.setName(request.name().trim());
        user.setTimezone(request.timezone().trim());
        user.setPreferredLanguage(lang);
        user.setWorkingHoursStart(request.workingHoursStart());
        user.setWorkingHoursEnd(request.workingHoursEnd());
        user.setBreakMinutes(request.breakMinutes());
        return userMapper.toResponse(userRepository.save(user));
    }
}
