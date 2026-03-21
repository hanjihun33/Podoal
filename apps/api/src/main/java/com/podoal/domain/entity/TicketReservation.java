package com.podoal.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "ticket_reservation",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_reservation_hold", columnNames = {"hold_id"})
        }
)
public class TicketReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "reservation_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "hold_id", nullable = false)
    private UUID holdId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false, length = 100)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationRecordStatus status;

    @Column(name = "confirmed_at", nullable = false)
    private OffsetDateTime confirmedAt;

    protected TicketReservation() {
    }

    public TicketReservation(
            UUID holdId,
            UUID eventId,
            String userId,
            ReservationRecordStatus status,
            OffsetDateTime confirmedAt
    ) {
        this.holdId = holdId;
        this.eventId = eventId;
        this.userId = userId;
        this.status = status;
        this.confirmedAt = confirmedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getUserId() {
        return userId;
    }

    public ReservationRecordStatus getStatus() {
        return status;
    }

    public OffsetDateTime getConfirmedAt() {
        return confirmedAt;
    }
}
