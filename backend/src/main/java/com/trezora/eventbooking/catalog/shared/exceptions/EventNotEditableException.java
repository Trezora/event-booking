package com.trezora.eventbooking.catalog.shared.exceptions;

import com.trezora.eventbooking.catalog.domain.enums.EventStatus;
import com.trezora.eventbooking.shared.exception.ConflictException;

public class EventNotEditableException extends ConflictException {
    public EventNotEditableException(EventStatus status, String action) {
        super("Cannot " + action + " an event in status " + status);
    }

    public EventNotEditableException(String message) {
        super(message);
    }
}
