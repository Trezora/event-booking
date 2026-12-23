package com.trezora.eventbooking.catalog.shared.exceptions;

import com.trezora.eventbooking.shared.exception.ConflictException;

public class EventCannotBePublishedException extends ConflictException {
    public EventCannotBePublishedException(String reason) {
        super("Event cannot be published: " + reason);
    }
}
