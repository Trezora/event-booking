package com.trezora.eventbooking.identity.application.queries;

import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.shared.exceptions.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GetCurrentUserQueryHandler {

    private final UserRepository userRepository;

    public UserResponse handle(GetCurrentUserQuery query) {
        return userRepository.findById(query.userId())
                .map(UserResponse::from)
                .orElseThrow(UserNotFoundException::new);
    }
}
