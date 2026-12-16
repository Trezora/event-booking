package com.trezora.eventbooking.identity.application.commands;

import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.shared.exceptions.CannotModifyOwnAccountException;
import com.trezora.eventbooking.identity.shared.exceptions.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class RevokeRoleCommandHandler {

    private final UserRepository userRepository;

    public void handle(RevokeRoleCommand command) {
        if (command.targetUserId().equals(command.actorId())) {
            throw new CannotModifyOwnAccountException();
        }
        User user = userRepository.findById(command.targetUserId())
                .orElseThrow(UserNotFoundException::new);
        user.revokeRole(command.role());
    }
}