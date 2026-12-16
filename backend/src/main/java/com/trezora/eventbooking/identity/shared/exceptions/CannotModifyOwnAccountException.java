package com.trezora.eventbooking.identity.shared.exceptions;

import com.trezora.eventbooking.shared.exception.ConflictException;

public class CannotModifyOwnAccountException extends ConflictException {
    public CannotModifyOwnAccountException() {
        super("Admins cannot disable or change roles of their own account");
    }
}
