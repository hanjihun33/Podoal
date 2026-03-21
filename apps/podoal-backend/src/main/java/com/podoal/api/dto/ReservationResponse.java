package com.podoal.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ReservationResponse(
        UUID reservationId,
        UUID eventId,
        List<UUID> seatIds,
        String userId,
        ReservationStatus status,
        OffsetDateTime confirmedAt
) {
}
