package com.trezora.eventbooking.catalog.domain.valueobjects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

@Embeddable
public record Money(
        @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
        BigDecimal amount,

        @JdbcTypeCode(SqlTypes.CHAR)
        @Column(name = "currency", nullable = false, length = 3)
        String currency
) {
    public static final String DEFAULT_CURRENCY = "GEL";

    public Money {
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(currency, "currency is required");
        Currency c = Currency.getInstance(currency.strip().toUpperCase());
        currency = c.getCurrencyCode();
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("price must not be negative");
        }
        try  {
            amount = amount.setScale(c.getDefaultFractionDigits(), RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "price has more than" + c.getDefaultFractionDigits() + " decimal places");
        }
    }

    public static Money of(String amount, String currency) {
        return new Money(new BigDecimal(amount), currency);
    }

    public static Money gel(String amount) {
        return of(amount, DEFAULT_CURRENCY);
    }

    public boolean isFree() {
        return amount.signum() == 0;
    }

    public long toMinorUnits() {
        return amount.movePointRight(amount.scale()).longValueExact();
    }

    public Money times(int quantity) {
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)), currency);
    }
}
