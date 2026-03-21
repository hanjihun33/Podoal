package com.podoal.domain.repository;

import com.podoal.domain.entity.TicketEvent;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketEventRepository extends JpaRepository<TicketEvent, UUID> {

    @Query("""
            select e
            from TicketEvent e
            where (:fromDateTime is null or e.startAt >= :fromDateTime)
              and (:toDateTimeExclusive is null or e.startAt < :toDateTimeExclusive)
              and (:cursorId is null or e.id > :cursorId)
            order by e.id asc
            """)
    List<TicketEvent> findEventsPage(
            @Param("fromDateTime") OffsetDateTime fromDateTime,
            @Param("toDateTimeExclusive") OffsetDateTime toDateTimeExclusive,
            @Param("cursorId") UUID cursorId,
            Pageable pageable
    );
}
