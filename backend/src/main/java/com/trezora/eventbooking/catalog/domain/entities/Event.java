package com.trezora.eventbooking.catalog.domain.entities;

import com.trezora.eventbooking.catalog.domain.enums.EventCategory;
import com.trezora.eventbooking.catalog.domain.enums.EventStatus;
import com.trezora.eventbooking.catalog.domain.valueobjects.Venue;
import com.trezora.eventbooking.catalog.shared.exceptions.*;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;

@Entity
@Table(name = "events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    public static final String DEFAULT_TIMEZONE = "Asia/Tbilisi";

    @Id
    private UUID id;

    @Column(name = "organizer_id",  nullable = false, updatable = false)
    private UUID organizerId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 180)
    private String slug;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EventCategory category;

    @Embedded
    private Venue venue;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at",  nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<TicketType> ticketTypes = new ArrayList<>();

    public static Event createDraft (UUID organizerId,
                                     String title,
                                     String slug,
                                     String description,
                                     EventCategory category,
                                     Venue venue,
                                     Instant startsAt,
                                     Instant endsAt,
                                     String timezone,
                                     Instant now
    ) {
        Event event = new Event();
        event.id = UUID.randomUUID();
        event.organizerId = Objects.requireNonNull(organizerId, "organizerId is required");
        event.slug = requireText(slug, "slug");
        event.status = EventStatus.DRAFT;
        event.createdAt = now;
        event.applyDetails(title, description, category, venue, startsAt, endsAt, timezone, now);
        return event;
    }

    public void updateDetails(String title,
                              String description,
                              EventCategory category,
                              Venue venue,
                              Instant startsAt,
                              Instant endsAt,
                              String timezone,
                              Instant now) {
        requireStatus(EventStatus.DRAFT, "edit details of");
        applyDetails(title, description, category, venue, startsAt, endsAt, timezone, now);
    }

    public void updateDescription(String description, Instant now) {
        if (status == EventStatus.CANCELLED) {
            throw new EventNotEditableException(status, "edit");
        }
        this.description = normalize(description);
        touch(now);
    }

    public TicketType addTicketType(TicketTypeSpec spec, Instant now) {
        requireStatus(EventStatus.DRAFT, "add ticket types to");
        ensureNameIsFree(spec.name(), null);
        TicketType ticketType = TicketType.create(this, spec, ticketTypes.size(), now);
        validateSalesWindow(ticketType.getSalesStartAt(), ticketType.getSalesEndAt());
        ticketTypes.add(ticketType);
        touch(now);
        return ticketType;
    }

    public void updateTicketType(UUID ticketTypeId, TicketTypeSpec spec, Instant now) {
        requireStatus(EventStatus.DRAFT, "change ticket types of");
        TicketType ticketType = findTicketType(ticketTypeId);
        ensureNameIsFree(spec.name(), ticketType);
        validateSalesWindow(spec.salesStartAt(), spec.salesEndAt());
        ticketType.update(spec, now);
        touch(now);
    }

    public void increaseTicketCapacity(UUID ticketTypeId, int newCapacity, Instant now) {
        if (status == EventStatus.CANCELLED) {
            throw new EventNotEditableException(status, "change capacity of");
        }
        findTicketType(ticketTypeId).increaseCapacity(newCapacity, now);
        touch(now);
    }

    public void removeTicketType(UUID ticketTypeId, Instant now) {
        requireStatus(EventStatus.DRAFT, "remove ticket types from");
        TicketType ticketType = findTicketType(ticketTypeId);
        ticketTypes.remove(ticketType);
        touch(now);
    }

    public void publish(Instant now) {
        requireStatus(EventStatus.DRAFT, "publish");
        if (ticketTypes.isEmpty()) {
            throw new EventCannotBePublishedException("add at least one ticket type");
        }
        if (!startsAt.isAfter(now)) {
            throw new EventCannotBePublishedException("start time is in the past");
        }
        this.status = EventStatus.PUBLISHED;
        this.publishedAt = now;
        touch(now);
        // registerEvent(new EventPublished());
    }

    public void cancel(String reason, Instant now) {
        requireStatus(EventStatus.PUBLISHED, "cancel");
        if (!endsAt.isAfter(now)) {
            throw new EventNotEditableException("Cannot cancel an event that has already ended");
        }
        this.status = EventStatus.CANCELLED;
        this.cancelledAt = now;
        this.cancellationReason = normalize(reason);
        touch(now);
        // registerEvent(new EventCancelled());
    }

    public boolean isOwnedBy(UUID userId) {
        return organizerId.equals(userId);
    }

    public boolean isDraft() {
        return status == EventStatus.DRAFT;
    }

    public boolean isPubliclyVisible() {
        return status != EventStatus.DRAFT;
    }

    public List<TicketType> getTicketTypes() {
        return Collections.unmodifiableList(ticketTypes);
    }

    private void applyDetails(String title,
                              String description,
                              EventCategory category,
                              Venue venue,
                              Instant startsAt,
                              Instant endsAt,
                              String timezone,
                              Instant now) {
        Objects.requireNonNull(startsAt, "startsAt is required");
        Objects.requireNonNull(endsAt, "endsAt is required");
        if (!startsAt.isAfter(now)) {
            throw new InvalidEventScheduleException("Event must start in the future");
        }
        if (!endsAt.isAfter(startsAt)) {
            throw new InvalidEventScheduleException("Event must end after it starts");
        }
        this.title = requireText(title, "title");
        this.description = normalize(description);
        this.category = Objects.requireNonNull(category, "category is required");
        this.venue = Objects.requireNonNull(venue, "venue is required");
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.timezone = validZone(timezone);
        ticketTypes.forEach(t -> validateSalesWindow(t.getSalesStartAt(), t.getSalesEndAt()));
        touch(now);
    }

    private void validateSalesWindow(Instant salesStartAt, Instant salesEndAt) {
        if (salesEndAt != null && salesEndAt.isAfter(startsAt)) {
            throw new InvalidEventScheduleException("Ticket sales must end before the event starts");
        }
        if (salesStartAt != null && !salesStartAt.isBefore(startsAt)) {
            throw new InvalidEventScheduleException("Ticket sales must start before the event starts");
        }
    }

    private static String validZone(String timezone) {
        String zone = timezone == null || timezone.isBlank() ? DEFAULT_TIMEZONE : timezone.strip();
        try {
            return ZoneId.of(zone).getId();
        } catch (DateTimeException e) {
            throw new InvalidEventScheduleException("Unknown timezone: " + zone);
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

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void requireStatus(EventStatus required, String action) {
        if (status != required) {
            throw new EventNotEditableException(status, action);
        }
    }

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    private void ensureNameIsFree(String name, TicketType except) {
        boolean taken = ticketTypes.stream()
                .anyMatch(t -> t != except && t.hasName(name));
        if (taken) {
            throw new DuplicateTicketTypeNameException(name.strip());
        }
    }

    private TicketType findTicketType(UUID ticketTypeId) {
        return ticketTypes.stream()
                .filter(t -> t.getId().equals(ticketTypeId))
                .findFirst()
                .orElseThrow(() -> new TicketTypeNotFoundException(ticketTypeId));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Event other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Event{id=" + id + ", slug='" + slug + "', status=" + status + "}";
    }
}
