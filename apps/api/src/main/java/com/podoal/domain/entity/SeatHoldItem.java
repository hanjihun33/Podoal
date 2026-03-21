package com.podoal.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

@Entity
@Table(
        name = "seat_hold_item",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hold_item_hold_seat", columnNames = {"hold_id", "seat_id"})
        },
        indexes = {
                @Index(name = "idx_hold_item_seat", columnList = "seat_id")
        }
)
public class SeatHoldItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seat_hold_item_id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "hold_id", nullable = false)
    private UUID holdId;

    @Column(name = "seat_id", nullable = false)
    private UUID seatId;

    protected SeatHoldItem() {
    }

    public SeatHoldItem(UUID holdId, UUID seatId) {
        this.holdId = holdId;
        this.seatId = seatId;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public UUID getSeatId() {
        return seatId;
    }
}
