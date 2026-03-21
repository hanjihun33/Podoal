package com.podoal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmHoldRequest(
        @NotBlank @Size(max = 120) String paymentId
) {
}
