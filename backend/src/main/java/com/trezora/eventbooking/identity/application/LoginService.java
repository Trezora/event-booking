package com.trezora.eventbooking.identity.application;

import com.trezora.eventbooking.identity.application.dtos.AuthResponse;
import com.trezora.eventbooking.identity.application.dtos.LoginRequest;
import com.trezora.eventbooking.identity.domain.entities.RefreshToken;
import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.RefreshTokenRepository;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.security.TokenService;
import com.trezora.eventbooking.identity.shared.exceptions.InvalidCredentialsException;
import com.trezora.eventbooking.shared.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LoginService {

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public AuthResponse login(LoginRequest request, String userAgent, String ipAddress) {
        Instant now = Instant.now(clock);

        String email = request.email().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (!user.canLogIn(now)) {
            throw new InvalidCredentialsException();
        }

        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.recordFailedLogin(now, MAX_FAILED_ATTEMPTS,  LOCK_DURATION);
            throw new InvalidCredentialsException();
        }

        user.recordSuccessfulLogin(now);

        String accessToken = tokenService.createAccessToken(user);

        String refreshToken = tokenService.generateRefreshToken();

        refreshTokenRepository.save(RefreshToken.issue(
                user.getId(),
                tokenService.hash(refreshToken),
                UUID.randomUUID(),
                tokenService.refreshTokenExpiry(),
                userAgent,
                ipAddress
        ));

        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.accessTokenTtl().toSeconds()
        );
    }
}
