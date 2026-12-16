package com.trezora.eventbooking.identity.application.queries;

import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.persistence.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GetUsersListQueryHandler {

    private final UserRepository userRepository;

    public List<UserResponse> handle() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }
}
