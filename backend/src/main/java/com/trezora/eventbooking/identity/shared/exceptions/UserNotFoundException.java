package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.NotFoundException;

public class UserNotFoundException extends NotFoundException {
    public UserNotFoundException() {
        super("User not found");
    }
}
