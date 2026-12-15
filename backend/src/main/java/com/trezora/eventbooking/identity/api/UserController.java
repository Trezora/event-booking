package com.trezora.eventbooking.identity.api;

import com.trezora.eventbooking.identity.application.UserService;
import com.trezora.eventbooking.identity.application.dtos.UserResponse;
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

    private final UserService userService;

    @GetMapping
    public UserResponse getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        String subject = Objects.requireNonNull(jwt.getSubject(), "JWT has no subject");
        return userService.getCurrentUser(UUID.fromString(subject));
    }
}
