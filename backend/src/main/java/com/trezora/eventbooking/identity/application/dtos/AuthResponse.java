package com.trezora.eventbooking.identity.application.dtos;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {}
