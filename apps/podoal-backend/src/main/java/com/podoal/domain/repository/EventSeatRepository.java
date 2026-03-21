package com.podoal.domain.repository;

import com.podoal.domain.entity.EventSeat;
import com.podoal.domain.entity.EventSeatStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventSeatRepository extends JpaRepository<EventSeat, UUID> {

    @Query("""
            select s
            from EventSeat s
            where s.event.id = :eventId
              and (:section is null or s.section = :section)
              and (:status is null or s.status = :status)
            order by s.section asc, s.rowLabel asc, s.seatNumber asc
            """)
    List<EventSeat> findByEventAndFilters(
            @Param("eventId") UUID eventId,
            @Param("section") String section,
            @Param("status") EventSeatStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s
            from EventSeat s
            where s.event.id = :eventId
              and s.id in :seatIds
            order by s.id asc
            """)
    List<EventSeat> findAllForUpdateByEventIdAndSeatIds(
            @Param("eventId") UUID eventId,
            @Param("seatIds") List<UUID> seatIds
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s
            from EventSeat s
            where s.holdId = :holdId
            order by s.id asc
            """)
    List<EventSeat> findAllForUpdateByHoldId(@Param("holdId") UUID holdId);
}
