package com.trezora.eventbooking.identity.application;

import com.trezora.eventbooking.identity.application.dtos.AuthResponse;
import com.trezora.eventbooking.identity.domain.entities.RefreshToken;
import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.RefreshTokenRepository;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.security.TokenService;
import com.trezora.eventbooking.identity.shared.exceptions.InvalidRefreshTokenException;
import com.trezora.eventbooking.shared.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    private final TokenService tokenService;

    private final JwtProperties jwtProperties;
    private final Clock clock;

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResponse refresh(String rawRefreshToken, String userAgent, String ipAddress) {

        Instant now = Instant.now(clock);

        RefreshToken current = refreshTokenRepository
                .findByTokenHashForUpdate(tokenService.hash(rawRefreshToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (current.isRevoked()) {
            refreshTokenRepository.revokeFamily(current.getFamilyId(), now);
            throw new InvalidRefreshTokenException();
        }

        if (current.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(current.getUserId())
                .orElseThrow(InvalidRefreshTokenException::new);
        if (!user.canLogIn(now)) {
            refreshTokenRepository.revokeFamily(current.getFamilyId(), now);
            throw new InvalidRefreshTokenException();
        }

        String newRawRefreshToken = tokenService.generateRefreshToken();
        RefreshToken next = RefreshToken.issue(
                user.getId(),
                tokenService.hash(newRawRefreshToken),
                current.getFamilyId(),
                tokenService.refreshTokenExpiry(),
                userAgent,
                ipAddress
        );
        refreshTokenRepository.save(next);
        current.markReplacedBy(next.getId(), now);

        return new AuthResponse(
                tokenService.createAccessToken(user),
                newRawRefreshToken,
                "Bearer",
                jwtProperties.accessTokenTtl().toSeconds()
        );
    }
}
