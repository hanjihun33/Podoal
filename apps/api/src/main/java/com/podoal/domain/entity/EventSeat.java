package com.podoal.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "event_seat",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_event_seat_position",
                        columnNames = {"event_id", "section_name", "row_label", "seat_number"}
                )
        },
        indexes = {
                @Index(name = "idx_event_seat_event_status", columnList = "event_id,status"),
                @Index(name = "idx_event_seat_hold_expires", columnList = "hold_expires_at")
        }
)
public class EventSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "seat_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private TicketEvent event;

    @Column(name = "section_name", nullable = false, length = 40)
    private String section;

    @Column(name = "row_label", nullable = false, length = 20)
    private String rowLabel;

    @Column(name = "seat_number", nullable = false)
    private Integer seatNumber;

    @Column(name = "price", nullable = false)
    private Integer price;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EventSeatStatus status = EventSeatStatus.AVAILABLE;

    @Column(name = "hold_id")
    private UUID holdId;

    @Column(name = "hold_expires_at")
    private OffsetDateTime holdExpiresAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected EventSeat() {
    }

    public UUID getId() {
        return id;
    }

    public TicketEvent getEvent() {
        return event;
    }

    public String getSection() {
        return section;
    }

    public String getRowLabel() {
        return rowLabel;
    }

    public Integer getSeatNumber() {
        return seatNumber;
    }

    public Integer getPrice() {
        return price;
    }

    public EventSeatStatus getStatus() {
        return status;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public OffsetDateTime getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public boolean isHeldAndNotExpired(OffsetDateTime now) {
        return status == EventSeatStatus.HELD && holdExpiresAt != null && holdExpiresAt.isAfter(now);
    }

    public boolean isHeldAndExpired(OffsetDateTime now) {
        return status == EventSeatStatus.HELD && (holdExpiresAt == null || !holdExpiresAt.isAfter(now));
    }

    public void placeHold(UUID holdId, OffsetDateTime expiresAt) {
        this.status = EventSeatStatus.HELD;
        this.holdId = holdId;
        this.holdExpiresAt = expiresAt;
    }

    public void releaseHold() {
        this.status = EventSeatStatus.AVAILABLE;
        this.holdId = null;
        this.holdExpiresAt = null;
    }

    public void markSold() {
        this.status = EventSeatStatus.SOLD;
        this.holdId = null;
        this.holdExpiresAt = null;
    }
}
