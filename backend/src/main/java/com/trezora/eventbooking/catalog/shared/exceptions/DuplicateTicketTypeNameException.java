package com.trezora.eventbooking.catalog.shared.exceptions;

import com.trezora.eventbooking.shared.exception.ConflictException;

public class DuplicateTicketTypeNameException extends ConflictException {
    public DuplicateTicketTypeNameException(String name) {
        super("A ticket type named '" + name + "' already exists for this event");
    }
}