package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.ConflictException;

public class EmailAlreadyUsedException extends ConflictException {
    public EmailAlreadyUsedException() {
        super("Email is already registered");
    }
}
