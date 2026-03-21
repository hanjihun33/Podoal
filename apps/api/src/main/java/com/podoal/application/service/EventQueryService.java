package com.podoal.application.service;

import com.podoal.api.dto.EventListResponse;
import com.podoal.api.dto.EventSeatListResponse;
import com.podoal.api.dto.EventSummaryResponse;
import com.podoal.api.dto.SeatResponse;
import com.podoal.api.dto.SeatStatus;
import com.podoal.api.exception.BadRequestException;
import com.podoal.api.exception.NotFoundException;
import com.podoal.domain.entity.EventSeat;
import com.podoal.domain.entity.EventSeatStatus;
import com.podoal.domain.entity.TicketEvent;
import com.podoal.domain.repository.EventSeatRepository;
import com.podoal.domain.repository.TicketEventRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventQueryService {

    private final TicketEventRepository eventRepository;
    private final EventSeatRepository seatRepository;

    public EventQueryService(TicketEventRepository eventRepository, EventSeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    @Transactional(readOnly = true)
    public EventListResponse listEvents(LocalDate fromDate, LocalDate toDate, String cursor, Integer size) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("INVALID_DATE_RANGE", "fromDate는 toDate보다 클 수 없습니다.");
        }

        OffsetDateTime fromDateTime = fromDate == null ? null : fromDate.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime toDateTimeExclusive = toDate == null
                ? null
                : toDate.plusDays(1L).atStartOfDay().atOffset(ZoneOffset.UTC);
        UUID cursorId = parseCursor(cursor);

        List<TicketEvent> events = eventRepository.findEventsPage(
                fromDateTime,
                toDateTimeExclusive,
                cursorId,
                PageRequest.of(0, size)
        );

        String nextCursor = events.size() == size ? events.get(events.size() - 1).getId().toString() : null;
        List<EventSummaryResponse> items = events.stream()
                .map(this::toEventSummary)
                .toList();

        return new EventListResponse(items, nextCursor);
    }

    @Transactional(readOnly = true)
    public EventSeatListResponse listEventSeats(UUID eventId, String section, SeatStatus status) {
        if (!eventRepository.existsById(eventId)) {
            throw new NotFoundException("EVENT_NOT_FOUND", "존재하지 않는 공연입니다.");
        }

        String normalizedSection = (section == null || section.isBlank()) ? null : section.trim();
        EventSeatStatus seatStatus = status == null ? null : EventSeatStatus.valueOf(status.name());

        List<SeatResponse> seats = seatRepository.findByEventAndFilters(eventId, normalizedSection, seatStatus).stream()
                .map(this::toSeatResponse)
                .toList();

        return new EventSeatListResponse(eventId, seats);
    }

    private UUID parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }

        try {
            return UUID.fromString(cursor);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("INVALID_CURSOR", "cursor 형식이 올바르지 않습니다.");
        }
    }

    private EventSummaryResponse toEventSummary(TicketEvent event) {
        return new EventSummaryResponse(
                event.getId(),
                event.getTitle(),
                event.getVenue(),
                event.getStartAt(),
                event.getEndAt()
        );
    }

    private SeatResponse toSeatResponse(EventSeat seat) {
        return new SeatResponse(
                seat.getId(),
                seat.getSection(),
                seat.getRowLabel(),
                seat.getSeatNumber(),
                SeatStatus.valueOf(seat.getStatus().name()),
                seat.getPrice()
        );
    }
}
