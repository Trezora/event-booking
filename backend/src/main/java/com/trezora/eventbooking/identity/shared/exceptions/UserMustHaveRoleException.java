package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.ConflictException;

public class UserMustHaveRoleException extends ConflictException {
    public UserMustHaveRoleException() {
        super("A user must have at least one role");
    }
}
