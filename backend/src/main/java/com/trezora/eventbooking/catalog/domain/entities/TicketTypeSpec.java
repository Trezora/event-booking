package com.trezora.eventbooking.catalog.domain.entities;

import com.trezora.eventbooking.catalog.domain.valueobjects.Money;

import java.time.Instant;
import java.util.Objects;

public record TicketTypeSpec(
        String name,
        String description,
        Money price,
        int capacity,
        int maxPerOrder,
        Instant salesStartAt,
        Instant salesEndAt
) {
    public TicketTypeSpec {
        Objects.requireNonNull(name, "name is required");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }
}
