package com.trezora.eventbooking.identity.application.commands;

public record LoginUserCommand(
        String email,
        String password,
        String ipAddress,
        String userAgent
) {
    @Override
    public String toString() {
        return "LoginCommand[email=%s, ipAddress=%s, userAgent=%s, password=***]"
                .formatted(email, ipAddress, userAgent);
    }
}