package com.podoal.api.dto;

import java.util.List;
import java.util.UUID;

public record EventSeatListResponse(
        UUID eventId,
        List<SeatResponse> seats
) {
    public static EventSeatListResponse empty(UUID eventId) {
        return new EventSeatListResponse(eventId, List.of());
    }
}
