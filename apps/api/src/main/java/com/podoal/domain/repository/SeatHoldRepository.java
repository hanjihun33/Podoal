package com.podoal.domain.repository;

import com.podoal.domain.entity.SeatHold;
import com.podoal.domain.entity.SeatHoldStatus;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatHoldRepository extends JpaRepository<SeatHold, UUID> {

    Optional<SeatHold> findFirstByIdempotencyKeyAndUserIdOrderByCreatedAtDesc(String idempotencyKey, String userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from SeatHold h where h.id = :holdId")
    Optional<SeatHold> findByIdForUpdate(@Param("holdId") UUID holdId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select h
            from SeatHold h
            where h.status = :status
              and h.expiresAt <= :now
            order by h.expiresAt asc
            """)
    List<SeatHold> findExpiredForUpdate(
            @Param("status") SeatHoldStatus status,
            @Param("now") OffsetDateTime now,
            Pageable pageable
    );
}
