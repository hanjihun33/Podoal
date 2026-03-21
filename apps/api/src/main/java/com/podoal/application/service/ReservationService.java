package com.podoal.application.service;

import com.podoal.api.dto.ConfirmHoldRequest;
import com.podoal.api.dto.CreateHoldRequest;
import com.podoal.api.dto.HoldResponse;
import com.podoal.api.dto.HoldStatus;
import com.podoal.api.dto.ReservationResponse;
import com.podoal.api.dto.ReservationStatus;
import com.podoal.api.exception.BadRequestException;
import com.podoal.api.exception.ConflictException;
import com.podoal.api.exception.NotFoundException;
import com.podoal.domain.entity.EventSeat;
import com.podoal.domain.entity.EventSeatStatus;
import com.podoal.domain.entity.ReservationRecordStatus;
import com.podoal.domain.entity.SeatHold;
import com.podoal.domain.entity.SeatHoldItem;
import com.podoal.domain.entity.SeatHoldStatus;
import com.podoal.domain.entity.TicketReservation;
import com.podoal.domain.repository.EventSeatRepository;
import com.podoal.domain.repository.SeatHoldItemRepository;
import com.podoal.domain.repository.SeatHoldRepository;
import com.podoal.domain.repository.TicketEventRepository;
import com.podoal.domain.repository.TicketReservationRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private final TicketEventRepository eventRepository;
    private final EventSeatRepository seatRepository;
    private final SeatHoldRepository holdRepository;
    private final SeatHoldItemRepository holdItemRepository;
    private final TicketReservationRepository reservationRepository;

    @Value("${podoal.hold.ttl-seconds:180}")
    private long holdTtlSeconds;

    public ReservationService(
            TicketEventRepository eventRepository,
            EventSeatRepository seatRepository,
            SeatHoldRepository holdRepository,
            SeatHoldItemRepository holdItemRepository,
            TicketReservationRepository reservationRepository
    ) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
        this.holdRepository = holdRepository;
        this.holdItemRepository = holdItemRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional
    public HoldResponse createSeatHold(String idempotencyKey, CreateHoldRequest request) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        SeatHold existingHold = holdRepository.findFirstByIdempotencyKeyAndUserIdOrderByCreatedAtDesc(
                idempotencyKey,
                request.userId()
        ).orElse(null);

        if (existingHold != null) {
            if (existingHold.getStatus() == SeatHoldStatus.HELD && !existingHold.isExpired(now)) {
                return toHoldResponse(existingHold, loadHoldSeatIds(existingHold.getId()));
            }
            throw new ConflictException(
                    "IDEMPOTENCY_KEY_ALREADY_USED",
                    "이미 사용된 Idempotency-Key 입니다."
            );
        }

        if (!eventRepository.existsById(request.eventId())) {
            throw new NotFoundException("EVENT_NOT_FOUND", "존재하지 않는 공연입니다.");
        }

        List<UUID> requestedSeatIds = request.seatIds().stream()
                .sorted()
                .toList();
        List<UUID> distinctSeatIds = requestedSeatIds.stream().distinct().toList();

        if (requestedSeatIds.size() != distinctSeatIds.size()) {
            throw new BadRequestException("DUPLICATE_SEAT_ID", "seatIds에 중복 값이 포함되어 있습니다.");
        }

        List<EventSeat> seats = seatRepository.findAllForUpdateByEventIdAndSeatIds(request.eventId(), distinctSeatIds);
        if (seats.size() != distinctSeatIds.size()) {
            throw new NotFoundException("SEAT_NOT_FOUND", "요청한 좌석을 찾을 수 없습니다.");
        }

        for (EventSeat seat : seats) {
            if (seat.getStatus() == EventSeatStatus.SOLD) {
                throw new ConflictException("SEAT_ALREADY_SOLD", "이미 판매된 좌석이 포함되어 있습니다.");
            }

            if (seat.isHeldAndNotExpired(now)) {
                throw new ConflictException("SEAT_ALREADY_HELD", "이미 선점된 좌석이 포함되어 있습니다.");
            }

            if (seat.isHeldAndExpired(now)) {
                seat.releaseHold();
            }
        }

        OffsetDateTime expiresAt = now.plusSeconds(holdTtlSeconds);
        SeatHold hold = holdRepository.save(new SeatHold(
                request.eventId(),
                request.userId(),
                SeatHoldStatus.HELD,
                expiresAt,
                idempotencyKey
        ));

        for (EventSeat seat : seats) {
            seat.placeHold(hold.getId(), expiresAt);
        }
        seatRepository.saveAll(seats);

        List<SeatHoldItem> holdItems = distinctSeatIds.stream()
                .map(seatId -> new SeatHoldItem(hold.getId(), seatId))
                .toList();
        holdItemRepository.saveAll(holdItems);

        return toHoldResponse(hold, distinctSeatIds);
    }

    @Transactional
    public ReservationResponse confirmSeatHold(UUID holdId, ConfirmHoldRequest request) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        SeatHold hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new NotFoundException("HOLD_NOT_FOUND", "존재하지 않는 선점입니다."));

        if (hold.getStatus() == SeatHoldStatus.CONFIRMED) {
            TicketReservation existingReservation = reservationRepository.findByHoldId(holdId)
                    .orElseThrow(() -> new NotFoundException("RESERVATION_NOT_FOUND", "예약 정보를 찾을 수 없습니다."));
            return toReservationResponse(existingReservation, loadHoldSeatIds(holdId));
        }

        if (hold.getStatus() != SeatHoldStatus.HELD) {
            throw new ConflictException("INVALID_HOLD_STATUS", "확정 가능한 선점 상태가 아닙니다.");
        }

        if (hold.isExpired(now)) {
            expireHoldAndReleaseSeats(hold);
            throw new ConflictException("HOLD_EXPIRED", "만료된 선점입니다.");
        }

        List<UUID> seatIds = loadHoldSeatIds(holdId);
        if (seatIds.isEmpty()) {
            throw new ConflictException("SEAT_MAPPING_INVALID", "선점 좌석 정보가 올바르지 않습니다.");
        }

        List<EventSeat> seats = seatRepository.findAllForUpdateByEventIdAndSeatIds(hold.getEventId(), seatIds);
        if (seats.size() != seatIds.size()) {
            throw new ConflictException("SEAT_MAPPING_INVALID", "선점 좌석 정보가 올바르지 않습니다.");
        }

        for (EventSeat seat : seats) {
            if (seat.getStatus() != EventSeatStatus.HELD || !holdId.equals(seat.getHoldId())) {
                throw new ConflictException("SEAT_HOLD_MISMATCH", "선점 소유자가 일치하지 않는 좌석이 있습니다.");
            }
            if (seat.getHoldExpiresAt() == null || !seat.getHoldExpiresAt().isAfter(now)) {
                expireHoldAndReleaseSeats(hold);
                throw new ConflictException("HOLD_EXPIRED", "만료된 선점입니다.");
            }
        }

        for (EventSeat seat : seats) {
            seat.markSold();
        }
        seatRepository.saveAll(seats);

        hold.markConfirmed();
        holdRepository.save(hold);

        TicketReservation reservation = reservationRepository.save(new TicketReservation(
                hold.getId(),
                hold.getEventId(),
                hold.getUserId(),
                ReservationRecordStatus.CONFIRMED,
                now
        ));

        return toReservationResponse(reservation, seatIds);
    }

    @Transactional
    public void cancelSeatHold(UUID holdId) {
        SeatHold hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new NotFoundException("HOLD_NOT_FOUND", "존재하지 않는 선점입니다."));

        if (hold.getStatus() == SeatHoldStatus.CONFIRMED) {
            throw new ConflictException("HOLD_ALREADY_CONFIRMED", "이미 확정된 선점입니다.");
        }

        if (hold.getStatus() == SeatHoldStatus.CANCELED || hold.getStatus() == SeatHoldStatus.EXPIRED) {
            throw new ConflictException("INVALID_HOLD_STATUS", "취소 가능한 선점 상태가 아닙니다.");
        }

        releaseSeatsByHoldId(hold.getId());
        hold.markCanceled();
        holdRepository.save(hold);
    }

    @Transactional
    public int expireSeatHolds(int batchSize) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<SeatHold> expiredHolds = holdRepository.findExpiredForUpdate(
                SeatHoldStatus.HELD,
                now,
                org.springframework.data.domain.PageRequest.of(0, batchSize)
        );

        for (SeatHold hold : expiredHolds) {
            releaseSeatsByHoldId(hold.getId());
            hold.markExpired();
        }

        return expiredHolds.size();
    }

    private void expireHoldAndReleaseSeats(SeatHold hold) {
        releaseSeatsByHoldId(hold.getId());
        hold.markExpired();
        holdRepository.save(hold);
    }

    private void releaseSeatsByHoldId(UUID holdId) {
        List<EventSeat> heldSeats = seatRepository.findAllForUpdateByHoldId(holdId);
        for (EventSeat seat : heldSeats) {
            if (seat.getStatus() == EventSeatStatus.HELD && holdId.equals(seat.getHoldId())) {
                seat.releaseHold();
            }
        }
        seatRepository.saveAll(heldSeats);
    }

    private List<UUID> loadHoldSeatIds(UUID holdId) {
        return holdItemRepository.findByHoldId(holdId).stream()
                .map(SeatHoldItem::getSeatId)
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private HoldResponse toHoldResponse(SeatHold hold, List<UUID> seatIds) {
        return new HoldResponse(
                hold.getId(),
                hold.getEventId(),
                seatIds,
                hold.getUserId(),
                HoldStatus.HELD,
                hold.getExpiresAt(),
                hold.getCreatedAt()
        );
    }

    private ReservationResponse toReservationResponse(TicketReservation reservation, List<UUID> seatIds) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getEventId(),
                seatIds,
                reservation.getUserId(),
                ReservationStatus.CONFIRMED,
                reservation.getConfirmedAt()
        );
    }
}
