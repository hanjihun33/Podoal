package com.podoal.domain.repository;

import com.podoal.domain.entity.TicketReservation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketReservationRepository extends JpaRepository<TicketReservation, UUID> {

    Optional<TicketReservation> findByHoldId(UUID holdId);
}
