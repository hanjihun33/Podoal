package com.podoal.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record HoldResponse(
        UUID holdId,
        UUID eventId,
        List<UUID> seatIds,
        String userId,
        HoldStatus status,
        OffsetDateTime expiresAt,
        OffsetDateTime createdAt
) {
}
