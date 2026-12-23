package com.trezora.eventbooking.catalog.persistance;

import com.trezora.eventbooking.catalog.domain.entities.Event;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

    @EntityGraph(attributePaths = "ticketTypes")
    Optional<Event> findWithTicketTypesById(UUID id);

    @EntityGraph(attributePaths = "ticketTypes")
    Optional<Event> findWithTicketTypesBySlug(String slug);

    boolean existsBySlug(String slug);
}
