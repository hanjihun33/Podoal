package com.podoal.api.dto;

import java.util.List;

public record EventListResponse(
        List<EventSummaryResponse> items,
        String nextCursor
) {
    public static EventListResponse empty() {
        return new EventListResponse(List.of(), null);
    }
}
