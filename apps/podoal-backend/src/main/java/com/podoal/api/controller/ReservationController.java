package com.podoal.api.controller;

import com.podoal.application.service.ReservationService;
import com.podoal.api.dto.ConfirmHoldRequest;
import com.podoal.api.dto.CreateHoldRequest;
import com.podoal.api.dto.HoldResponse;
import com.podoal.api.dto.ReservationResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/reservations/holds")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<HoldResponse> createSeatHold(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(min = 8, max = 128) String idempotencyKey,
            @RequestBody @Valid CreateHoldRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(reservationService.createSeatHold(idempotencyKey, request));
    }

    @PostMapping("/{holdId}/confirm")
    public ResponseEntity<ReservationResponse> confirmSeatHold(
            @PathVariable UUID holdId,
            @RequestBody @Valid ConfirmHoldRequest request
    ) {
        return ResponseEntity.ok(reservationService.confirmSeatHold(holdId, request));
    }

    @DeleteMapping("/{holdId}")
    public ResponseEntity<Void> cancelSeatHold(@PathVariable UUID holdId) {
        reservationService.cancelSeatHold(holdId);
        return ResponseEntity.noContent().build();
    }
}
