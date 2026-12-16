package com.trezora.eventbooking.identity.application.dtos;

import com.trezora.eventbooking.identity.domain.entities.User;
import com.trezora.eventbooking.identity.domain.enums.UserStatus;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record AdminUserResponse(
        UUID id,
        String email,
        String displayName,
        UserStatus status,
        Set<String> roles,
        int failedLoginCount,
        Instant lockedUntil,
        Instant lastLoginAt,
        Instant emailVerifiedAt,
        Instant createdAt
) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getStatus(),
                user.getRoles().stream().map(Enum::name).collect(Collectors.toSet()),
                user.getFailedLoginCount(),
                user.getLockedUntil(),
                user.getLastLoginAt(),
                user.getEmailVerifiedAt(),
                user.getCreatedAt()
        );
    }
}