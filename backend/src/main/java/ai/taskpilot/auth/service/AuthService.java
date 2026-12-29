package ai.taskpilot.auth.service;

import ai.taskpilot.auth.dto.AuthResponse;
import ai.taskpilot.auth.dto.LoginRequest;
import ai.taskpilot.auth.dto.RegisterRequest;
import ai.taskpilot.user.dto.UserResponse;
import java.util.UUID;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    AuthResponse loginAsGuest();
    UserResponse getCurrentUser(UUID userId);
}
