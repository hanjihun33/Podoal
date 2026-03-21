package com.podoal.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record EventSummaryResponse(
        UUID eventId,
        String title,
        String venue,
        OffsetDateTime startAt,
        OffsetDateTime endAt
) {
}
