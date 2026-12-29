package ai.taskpilot.auth.service;

import ai.taskpilot.auth.dto.AuthResponse;
import ai.taskpilot.auth.dto.LoginRequest;
import ai.taskpilot.auth.dto.RegisterRequest;
import ai.taskpilot.common.TimezoneUtils;
import ai.taskpilot.exception.ApiException;
import ai.taskpilot.security.JwtService;
import ai.taskpilot.user.dto.UserResponse;
import ai.taskpilot.user.entity.User;
import ai.taskpilot.user.mapper.UserMapper;
import ai.taskpilot.user.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final String defaultTimezone;

    public AuthServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserMapper userMapper,
            @Value("${app.default-timezone:Asia/Kolkata}") String defaultTimezone
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.defaultTimezone = defaultTimezone;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict("An account with this email already exists");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setTimezone(TimezoneUtils.parseOrDefault(request.timezone(), defaultTimezone).getId());
        user.setPreferredLanguage(normalizeLanguage(request.preferredLanguage()));

        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved.getId(), saved.getEmail());
        return AuthResponse.bearer(token, userMapper.toResponse(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }

        String token = jwtService.generateToken(user.getId(), user.getEmail());
        return AuthResponse.bearer(token, userMapper.toResponse(user));
    }

    @Override
    @Transactional
    public AuthResponse loginAsGuest() {
        String shortId = UUID.randomUUID().toString().substring(0, 8);
        String guestEmail = "guest-" + shortId + "@guest.kriya.local";
        User guest = new User();
        guest.setName("Guest");
        guest.setEmail(guestEmail);
        // Unpredictable random password hash so the guest email cannot be hijacked via password login
        guest.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()));
        guest.setTimezone(TimezoneUtils.parseOrDefault(null, defaultTimezone).getId());
        guest.setPreferredLanguage("en-IN");

        User saved = userRepository.save(guest);
        String token = jwtService.generateToken(saved.getId(), saved.getEmail());
        return AuthResponse.bearer(token, userMapper.toResponse(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return userMapper.toResponse(user);
    }

    private String normalizeLanguage(String lang) {
        if (lang == null || lang.isBlank()) {
            return "en-IN";
        }
        String trimmed = lang.trim();
        if (!trimmed.equals("en-IN") && !trimmed.equals("te-IN")) {
            throw ApiException.badRequest("preferredLanguage must be 'en-IN' or 'te-IN'");
        }
        return trimmed;
    }
}
