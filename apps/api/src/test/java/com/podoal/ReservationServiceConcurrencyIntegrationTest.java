package com.podoal;

import com.podoal.api.dto.CreateHoldRequest;
import com.podoal.api.exception.ConflictException;
import com.podoal.application.service.ReservationService;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class ReservationServiceConcurrencyIntegrationTest {

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    private UUID eventId;
    private UUID seatId;

    @BeforeEach
    void setUp() {
        ensureSchemaInitialized();
        cleanupTables();

        eventId = UUID.randomUUID();
        seatId = UUID.randomUUID();

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        jdbcTemplate.update(
                "INSERT INTO ticket_event (event_id, title, venue, start_at, end_at) VALUES (?, ?, ?, ?, ?)",
                eventId.toString(),
                "Podoal Test Concert",
                "Olympic Hall",
                now.plusDays(1),
                now.plusDays(1).plusHours(2)
        );

        jdbcTemplate.update(
                """
                INSERT INTO event_seat
                (seat_id, event_id, section_name, row_label, seat_number, price, status, hold_id, hold_expires_at, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                seatId.toString(),
                eventId.toString(),
                "R",
                "1",
                1,
                120000,
                "AVAILABLE",
                null,
                null,
                0L
        );
    }

    @AfterEach
    void tearDown() {
        cleanupTables();
    }

    @Test
    void createSeatHold_whenConcurrentRequestsForSameSeat_onlyOneSucceeds() throws Exception {
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();
        List<Throwable> unexpectedErrors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            executor.submit(() -> {
                try {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));

                    CreateHoldRequest request = new CreateHoldRequest(
                            eventId,
                            List.of(seatId),
                            "user-" + idx
                    );

                    reservationService.createSeatHold("idem-key-" + idx + "-" + UUID.randomUUID(), request);
                    successCount.incrementAndGet();
                } catch (ConflictException ex) {
                    conflictCount.incrementAndGet();
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    done.countDown();
                }
            });
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        assertTrue(done.await(20, TimeUnit.SECONDS));
        executor.shutdownNow();

        assertTrue(unexpectedErrors.isEmpty(), "예상치 못한 예외가 발생했습니다: " + unexpectedErrors);
        assertEquals(1, successCount.get(), "동일 좌석 선점은 1건만 성공해야 합니다.");
        assertEquals(threadCount - 1, conflictCount.get(), "나머지 요청은 충돌로 실패해야 합니다.");

        Integer heldSeatCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_seat WHERE seat_id = ? AND status = 'HELD'",
                Integer.class,
                seatId.toString()
        );
        assertEquals(1, heldSeatCount);

        Integer holdCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM seat_hold WHERE event_id = ? AND status = 'HELD'",
                Integer.class,
                eventId.toString()
        );
        assertEquals(1, holdCount);
    }

    private void cleanupTables() {
        jdbcTemplate.update("DELETE FROM ticket_reservation");
        jdbcTemplate.update("DELETE FROM seat_hold_item");
        jdbcTemplate.update("DELETE FROM event_seat");
        jdbcTemplate.update("DELETE FROM seat_hold");
        jdbcTemplate.update("DELETE FROM ticket_event");
    }

    private void ensureSchemaInitialized() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = 'TICKET_EVENT'",
                Integer.class
        );

        if (tableCount == null || tableCount == 0) {
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                    new ClassPathResource("db/migration/V1__init_ticketing_schema.sql")
            );
            populator.execute(dataSource);
        }
    }
}
