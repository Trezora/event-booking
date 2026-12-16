package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.dtos.UserResponse;
import com.trezora.eventbooking.identity.application.queries.GetCurrentUserQuery;
import com.trezora.eventbooking.identity.application.queries.GetCurrentUserQueryHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final GetCurrentUserQueryHandler getCurrentUserQueryHandler;

    @GetMapping
    public UserResponse getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(Objects.requireNonNull(jwt.getSubject(), "JWT subject is required"));
        return getCurrentUserQueryHandler.handle(new GetCurrentUserQuery(userId));
    }
}
