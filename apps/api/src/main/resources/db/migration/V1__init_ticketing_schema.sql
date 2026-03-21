CREATE TABLE ticket_event (
    event_id CHAR(36) PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    venue VARCHAR(150) NOT NULL,
    start_at TIMESTAMP(6) NOT NULL,
    end_at TIMESTAMP(6) NULL
);

CREATE INDEX idx_ticket_event_start_at ON ticket_event (start_at);

CREATE TABLE seat_hold (
    hold_id CHAR(36) PRIMARY KEY,
    event_id CHAR(36) NOT NULL,
    user_id VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_seat_hold_event FOREIGN KEY (event_id) REFERENCES ticket_event (event_id),
    CONSTRAINT uk_hold_idempotency_user UNIQUE (idempotency_key, user_id)
);

CREATE INDEX idx_hold_status_expires ON seat_hold (status, expires_at);

CREATE TABLE event_seat (
    seat_id CHAR(36) PRIMARY KEY,
    event_id CHAR(36) NOT NULL,
    section_name VARCHAR(40) NOT NULL,
    row_label VARCHAR(20) NOT NULL,
    seat_number INT NOT NULL,
    price INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    hold_id CHAR(36) NULL,
    hold_expires_at TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_event_seat_event FOREIGN KEY (event_id) REFERENCES ticket_event (event_id),
    CONSTRAINT uk_event_seat_position UNIQUE (event_id, section_name, row_label, seat_number)
);

CREATE INDEX idx_event_seat_event_status ON event_seat (event_id, status);
CREATE INDEX idx_event_seat_hold_expires ON event_seat (hold_expires_at);

CREATE TABLE seat_hold_item (
    seat_hold_item_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    hold_id CHAR(36) NOT NULL,
    seat_id CHAR(36) NOT NULL,
    CONSTRAINT fk_hold_item_hold FOREIGN KEY (hold_id) REFERENCES seat_hold (hold_id),
    CONSTRAINT fk_hold_item_seat FOREIGN KEY (seat_id) REFERENCES event_seat (seat_id),
    CONSTRAINT uk_hold_item_hold_seat UNIQUE (hold_id, seat_id)
);

CREATE INDEX idx_hold_item_seat ON seat_hold_item (seat_id);

CREATE TABLE ticket_reservation (
    reservation_id CHAR(36) PRIMARY KEY,
    hold_id CHAR(36) NOT NULL,
    event_id CHAR(36) NOT NULL,
    user_id VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    confirmed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_reservation_hold FOREIGN KEY (hold_id) REFERENCES seat_hold (hold_id),
    CONSTRAINT fk_reservation_event FOREIGN KEY (event_id) REFERENCES ticket_event (event_id),
    CONSTRAINT uk_reservation_hold UNIQUE (hold_id)
);
