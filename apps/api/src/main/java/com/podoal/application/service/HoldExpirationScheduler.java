package com.podoal.application.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "podoal.hold.expiration", name = "enabled", havingValue = "true")
public class HoldExpirationScheduler {

    private final ReservationService reservationService;

    public HoldExpirationScheduler(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @Scheduled(fixedDelayString = "${podoal.hold.expiration-interval-ms:5000}")
    public void expireSeatHolds() {
        reservationService.expireSeatHolds(100);
    }
}
