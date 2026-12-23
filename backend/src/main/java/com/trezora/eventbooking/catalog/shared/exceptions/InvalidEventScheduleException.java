package com.trezora.eventbooking.catalog.shared.exceptions;


import com.trezora.eventbooking.shared.exception.BadRequestException;

public class InvalidEventScheduleException extends BadRequestException {
    public InvalidEventScheduleException(String message) {
        super(message);
    }
}
