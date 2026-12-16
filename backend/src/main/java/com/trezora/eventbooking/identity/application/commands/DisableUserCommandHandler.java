package com.trezora.eventbooking.identity.application.commands;

import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.RefreshTokenRepository;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.shared.exceptions.CannotModifyOwnAccountException;
import com.trezora.eventbooking.identity.shared.exceptions.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
@Transactional
public class DisableUserCommandHandler {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    private final Clock clock;

    public void handle(DisableUserCommand command) {
        if (command.targetUserId().equals(command.actorId())) {
            throw new CannotModifyOwnAccountException();
        }

        User user = userRepository.findById(command.targetUserId())
                .orElseThrow(UserNotFoundException::new);

        user.disable();
        refreshTokenRepository.revokeAllForUser(user.getId(), clock.instant());
    }
}