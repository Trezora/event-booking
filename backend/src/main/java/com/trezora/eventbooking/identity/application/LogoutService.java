package com.trezora.eventbooking.identity.application;

import com.trezora.eventbooking.identity.persistence.RefreshTokenRepository;
import com.trezora.eventbooking.identity.security.TokenService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class LogoutService {

    private final RefreshTokenRepository refreshTokenRepository;

    private final TokenService tokenService;

    private final Clock clock;

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository
                .findByTokenHashForUpdate(tokenService.hash(rawRefreshToken))
                .ifPresent(token -> token.revoke(Instant.now(clock)));
    }
}
