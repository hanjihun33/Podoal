package com.podoal.api.dto;

import java.util.UUID;

public record SeatResponse(
        UUID seatId,
        String section,
        String row,
        Integer number,
        SeatStatus status,
        Integer price
) {
}
