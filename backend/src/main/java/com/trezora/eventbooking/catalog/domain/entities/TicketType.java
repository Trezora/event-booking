package com.trezora.eventbooking.catalog.domain.entities;

import com.trezora.eventbooking.catalog.domain.valueobjects.Money;
import com.trezora.eventbooking.catalog.shared.exceptions.InvalidEventScheduleException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "ticket_types")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TicketType {

    static final int MAX_PER_ORDER_LIMIT = 50;

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false, updatable = false)
    private Event event;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 500)
    private String description;

    @Embedded
    private Money price;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "max_per_order", nullable = false)
    private int maxPerOrder;

    @Column(name = "sales_start_at")
    private Instant salesStartAt;

    @Column(name = "sales_end_at")
    private Instant salesEndAt;

    @Column(name = "sort_order",  nullable = false)
    private int sortOrder;

    @CreationTimestamp
    @Column(name = "created_at",  nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static TicketType create(Event event,
                                    TicketTypeSpec spec,
                                    int sortOrder,
                                    Instant now) {
        TicketType ticketType = new TicketType();
        ticketType.id = UUID.randomUUID();
        ticketType.event = Objects.requireNonNull(event);
        ticketType.sortOrder = sortOrder;
        ticketType.createdAt = now;
        ticketType.apply(spec, now);
        return ticketType;
    }

    private void apply(TicketTypeSpec spec, Instant now) {
        Objects.requireNonNull(spec, "spec is required");
        if (spec.capacity() <= 0) {
            throw new InvalidEventScheduleException("Capacity must be greater than 0");
        }
        if (spec.maxPerOrder() < 1 || spec.maxPerOrder() > MAX_PER_ORDER_LIMIT) {
            throw new InvalidEventScheduleException("Max per order must be between 1 and " + MAX_PER_ORDER_LIMIT);
        }
        if (spec.salesStartAt() != null && spec.salesEndAt() != null
                && !spec.salesEndAt().isAfter(spec.salesStartAt())) {
            throw new InvalidEventScheduleException("Sales end must be after sales start");
        }
        this.name = spec.name().strip();
        this.description = spec.description() == null || spec.description().isBlank() ? null : spec.description().strip();
        this.price = Objects.requireNonNull(spec.price(), "price is required");
        this.capacity = spec.capacity();
        this.maxPerOrder = spec.maxPerOrder();
        this.salesStartAt = spec.salesStartAt();
        this.salesEndAt = spec.salesEndAt();
        this.updatedAt = now;
    }

    public void update(TicketTypeSpec spec, Instant now) {
        apply(spec, now);
    }

    public void increaseCapacity(int newCapacity, Instant now) {
        if (newCapacity < capacity) {
            throw new InvalidEventScheduleException(
                    "Capacity of a published ticket type can only be increased (current " + capacity + ")");
        }
        this.capacity = newCapacity;
        this.updatedAt = now;
    }

    public boolean hasName(String otherName) {
        return name.equalsIgnoreCase(otherName.strip());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TicketType other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "TicketType{id=" + id + ", name='" + name + "', capacity=" + capacity + "}";
    }
}
