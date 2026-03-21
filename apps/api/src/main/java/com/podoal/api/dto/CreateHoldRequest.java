package com.podoal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateHoldRequest(
        @NotNull UUID eventId,
        @NotEmpty @Size(min = 1, max = 4) List<@NotNull UUID> seatIds,
        @NotBlank @Size(max = 100) String userId
) {
}
