package com.trezora.eventbooking.identity.application.queries;

import com.trezora.eventbooking.identity.application.dtos.AdminUserResponse;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import com.trezora.eventbooking.identity.shared.exceptions.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GetUserByIdQueryHandler {

    private final UserRepository userRepository;

    public AdminUserResponse handle(GetUserByIdQuery query) {
        return userRepository.findById(query.userId())
                .map(AdminUserResponse::from)
                .orElseThrow(UserNotFoundException::new);
    }
}