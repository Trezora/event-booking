package com.trezora.eventbooking.identity.application.commands;

public record LogoutUserCommand(String refreshToken) {
    @Override
    public String toString() {
        return "LogoutCommand[refreshToken=***]";
    }
}