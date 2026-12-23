package com.trezora.eventbooking.catalog.domain.valueobjects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Objects;

@Embeddable
public record Venue(
        @Column(name = "venue_name",  nullable = false, length = 150)
        String name,

        @Column(name = "address_line", length = 255)
        String addressLine,

        @Column(name = "city", nullable = false, length = 100)
        String city,

        @JdbcTypeCode(SqlTypes.CHAR)
        @Column(name = "country_code",  nullable = false, length = 2)
        String countryCode
) {
    public Venue {
        name = requireText(name, "venue name");
        city = requireText(city, "city");
        addressLine = addressLine == null || addressLine.isBlank() ? null : addressLine.strip();
        if (countryCode.length() != 2) {
                throw new IllegalArgumentException("country code must be 2 letters (ISO 3166-1)");
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " is required");
        String stripped = value.strip();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return stripped;
    }
}
