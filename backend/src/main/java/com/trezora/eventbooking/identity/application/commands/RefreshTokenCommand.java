package com.trezora.eventbooking.identity.application.commands;

public record RefreshTokenCommand(
        String refreshToken,
        String ipAddress,
        String userAgent
) {
    @Override
    public String toString() {
        return "RefreshTokenCommand[ipAddress=%s, userAgent=%s, refreshToken=***]"
                .formatted(ipAddress, userAgent);
    }
}
