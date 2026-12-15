package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.UnauthorizedException;

public class InvalidCredentialsException extends UnauthorizedException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
