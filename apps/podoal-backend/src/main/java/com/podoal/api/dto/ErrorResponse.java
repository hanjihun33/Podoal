package com.podoal.api.dto;

public record ErrorResponse(
        String code,
        String message,
        String traceId
) {
}
