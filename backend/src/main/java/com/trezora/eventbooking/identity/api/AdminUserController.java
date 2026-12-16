package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.application.queries.GetUsersListQueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final GetUsersListQueryHandler getUsersListQueryHandler;

    @GetMapping
    public List<UserResponse> listUsers() {
        return getUsersListQueryHandler.handle();
    }
}
