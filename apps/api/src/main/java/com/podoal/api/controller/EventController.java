package com.podoal.api.controller;

import com.podoal.application.service.EventQueryService;
import com.podoal.api.dto.EventListResponse;
import com.podoal.api.dto.EventSeatListResponse;
import com.podoal.api.dto.SeatStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventQueryService eventQueryService;

    public EventController(EventQueryService eventQueryService) {
        this.eventQueryService = eventQueryService;
    }

    @GetMapping
    public ResponseEntity<EventListResponse> listEvents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size
    ) {
        return ResponseEntity.ok(eventQueryService.listEvents(fromDate, toDate, cursor, size));
    }

    @GetMapping("/{eventId}/seats")
    public ResponseEntity<EventSeatListResponse> listEventSeats(
            @PathVariable UUID eventId,
            @RequestParam(required = false) String section,
            @RequestParam(required = false) SeatStatus status
    ) {
        return ResponseEntity.ok(eventQueryService.listEventSeats(eventId, section, status));
    }
}
