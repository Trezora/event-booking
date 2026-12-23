package com.trezora.eventbooking.catalog.shared.exceptions;

import com.trezora.eventbooking.shared.exception.NotFoundException;

import java.util.UUID;

public class TicketTypeNotFoundException extends NotFoundException {
    public TicketTypeNotFoundException(UUID ticketTypeId) {
        super("Ticket type " + ticketTypeId + " not found");
    }
}