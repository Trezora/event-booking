package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.UnauthorizedException;

public class InvalidRefreshTokenException extends UnauthorizedException {
    public InvalidRefreshTokenException() {
        super("Invalid refresh token");
    }
}
