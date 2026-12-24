package ai.taskpilot.user.mapper;

import ai.taskpilot.user.dto.UserResponse;
import ai.taskpilot.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getTimezone(),
                user.getPreferredLanguage(),
                user.getWorkingHoursStart(),
                user.getWorkingHoursEnd(),
                user.getBreakMinutes(),
                user.getCreatedAt()
        );
    }
}
