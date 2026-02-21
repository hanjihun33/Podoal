package com.podoal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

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
        insertEvent(eventId, "Podoal Concert A");
        insertSeat(eventId, seatId, "R", "1", 1, 120000);
    }

    @AfterEach
    void tearDown() {
        cleanupTables();
    }

    @Test
    void listEvents_returnsInsertedEvents() throws Exception {
        UUID secondEventId = UUID.randomUUID();
        insertEvent(secondEventId, "Podoal Concert B");

        mockMvc.perform(get("/api/v1/events").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[*].title", hasItems("Podoal Concert A", "Podoal Concert B")));
    }

    @Test
    void listEventSeats_returnsSeatList() throws Exception {
        mockMvc.perform(get("/api/v1/events/{eventId}/seats", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.seats", hasSize(1)))
                .andExpect(jsonPath("$.seats[0].seatId").value(seatId.toString()))
                .andExpect(jsonPath("$.seats[0].status").value("AVAILABLE"));
    }

    @Test
    void createSeatHold_returnsConflict_whenSeatAlreadyHeld() throws Exception {
        Map<String, Object> firstRequest = Map.of(
                "eventId", eventId.toString(),
                "seatIds", List.of(seatId.toString()),
                "userId", "user-1"
        );
        Map<String, Object> secondRequest = Map.of(
                "eventId", eventId.toString(),
                "seatIds", List.of(seatId.toString()),
                "userId", "user-2"
        );

        mockMvc.perform(post("/api/v1/reservations/holds")
                        .header("Idempotency-Key", "hold-key-user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.holdId", notNullValue()));

        mockMvc.perform(post("/api/v1/reservations/holds")
                        .header("Idempotency-Key", "hold-key-user-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_ALREADY_HELD"));
    }

    @Test
    void createAndConfirmHold_flowSucceeds() throws Exception {
        Map<String, Object> request = Map.of(
                "eventId", eventId.toString(),
                "seatIds", List.of(seatId.toString()),
                "userId", "confirm-user"
        );

        String holdId = createHoldAndReturnId(request, "hold-key-confirm-user");

        mockMvc.perform(post("/api/v1/reservations/holds/{holdId}/confirm", holdId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentId":"payment-001"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId", notNullValue()))
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        String seatStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM event_seat WHERE seat_id = ?",
                String.class,
                seatId.toString()
        );
        assertEquals("SOLD", seatStatus);
    }

    @Test
    void cancelSeatHold_releasesSeat() throws Exception {
        Map<String, Object> request = Map.of(
                "eventId", eventId.toString(),
                "seatIds", List.of(seatId.toString()),
                "userId", "cancel-user"
        );

        String holdId = createHoldAndReturnId(request, "hold-key-cancel-user");

        mockMvc.perform(delete("/api/v1/reservations/holds/{holdId}", holdId))
                .andExpect(status().isNoContent());

        String seatStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM event_seat WHERE seat_id = ?",
                String.class,
                seatId.toString()
        );
        assertEquals("AVAILABLE", seatStatus);
    }

    private String createHoldAndReturnId(Map<String, Object> request, String idempotencyKey) throws Exception {
        String responseBody = mockMvc.perform(post("/api/v1/reservations/holds")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode body = objectMapper.readTree(responseBody);
        return body.get("holdId").asText();
    }

    private void insertEvent(UUID id, String title) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbcTemplate.update(
                "INSERT INTO ticket_event (event_id, title, venue, start_at, end_at) VALUES (?, ?, ?, ?, ?)",
                id.toString(),
                title,
                "Olympic Hall",
                now.plusDays(1),
                now.plusDays(1).plusHours(2)
        );
    }

    private void insertSeat(UUID eventId, UUID seatId, String section, String rowLabel, int seatNumber, int price) {
        jdbcTemplate.update(
                """
                INSERT INTO event_seat
                (seat_id, event_id, section_name, row_label, seat_number, price, status, hold_id, hold_expires_at, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                seatId.toString(),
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
