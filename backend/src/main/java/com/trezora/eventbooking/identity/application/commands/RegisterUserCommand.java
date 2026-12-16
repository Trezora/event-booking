package com.trezora.eventbooking.identity.application.commands;

public record RegisterUserCommand(
   String email,
   String password,
   String displayName
) {
    @Override
    public String toString() {
        return "RegisterUserCommand[email=%s, displayName=%s, password=***]"
                .formatted(email, displayName);
    }
}

