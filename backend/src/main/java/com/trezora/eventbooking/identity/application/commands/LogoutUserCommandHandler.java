package com.trezora.eventbooking.identity.application.commands;

import com.trezora.eventbooking.identity.persistence.RefreshTokenRepository;
import com.trezora.eventbooking.identity.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Transactional
public class LogoutUserCommandHandler {

    private final RefreshTokenRepository refreshTokenRepository;

    private final TokenService tokenService;

    private final Clock clock;

    public void handle(LogoutUserCommand command) {
        refreshTokenRepository
                .findByTokenHashForUpdate(tokenService.hash(command.refreshToken()))
                .ifPresent(token -> token.revoke(Instant.now(clock)));
    }

}
