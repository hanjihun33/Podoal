package com.podoal.bootstrap;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
public class LocalDemoDataInitializer implements ApplicationRunner {

    private static final UUID BLOOM_EVENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORBIT_EVENT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final JdbcTemplate jdbcTemplate;

    public LocalDemoDataInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Integer eventCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ticket_event", Integer.class);
        if (eventCount != null && eventCount > 0) {
            return;
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).withSecond(0).withNano(0);

        OffsetDateTime bloomStartAt = now.plusDays(5).withHour(20).withMinute(0);
        insertEvent(
                BLOOM_EVENT_ID,
                "Podoal Live: Midnight Bloom",
                "Olympic Hall",
                bloomStartAt,
                bloomStartAt.plusHours(2)
        );
        seedSection(BLOOM_EVENT_ID, "R", 3, 6, 198000);
        seedSection(BLOOM_EVENT_ID, "S", 3, 6, 143000);
        seedSection(BLOOM_EVENT_ID, "A", 2, 6, 99000);

        OffsetDateTime orbitStartAt = now.plusDays(12).withHour(19).withMinute(30);
        insertEvent(
                ORBIT_EVENT_ID,
                "Podoal Fan Meeting: Signal From Orbit",
                "Blue Square Mastercard Hall",
                orbitStartAt,
                orbitStartAt.plusHours(2)
        );
        seedSection(ORBIT_EVENT_ID, "R", 2, 5, 165000);
        seedSection(ORBIT_EVENT_ID, "S", 3, 5, 121000);
        seedSection(ORBIT_EVENT_ID, "A", 3, 5, 88000);
    }

    private void insertEvent(
            UUID eventId,
            String title,
            String venue,
            OffsetDateTime startAt,
            OffsetDateTime endAt
    ) {
        jdbcTemplate.update(
                "INSERT INTO ticket_event (event_id, title, venue, start_at, end_at) VALUES (?, ?, ?, ?, ?)",
                eventId.toString(),
                title,
                venue,
                startAt,
                endAt
        );
    }

    private void seedSection(UUID eventId, String section, int rowCount, int seatCountPerRow, int price) {
        for (int rowIndex = 0; rowIndex < rowCount; rowIndex++) {
            String rowLabel = String.valueOf((char) ('A' + rowIndex));

            for (int seatNumber = 1; seatNumber <= seatCountPerRow; seatNumber++) {
                jdbcTemplate.update(
                        """
                        INSERT INTO event_seat
                        (seat_id, event_id, section_name, row_label, seat_number, price, status, hold_id, hold_expires_at, version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        UUID.randomUUID().toString(),
                        eventId.toString(),
                        section,
                        rowLabel,
                        seatNumber,
                        price,
                        "AVAILABLE",
                        null,
                        null,
                        0L
                );
            }
        }
    }
}
