CREATE TABLE analytics_outbox
(
    id                 BINARY(16)   NOT NULL PRIMARY KEY,
    event_name         VARCHAR(100) NOT NULL,
    user_id            VARCHAR(100) NULL,
    device_id          VARCHAR(36)  NULL,
    properties         JSON         NOT NULL,
    occurred_at        DATETIME(3)  NOT NULL,
    delivery_status    VARCHAR(20)  NOT NULL,
    attempt_count      INT          NOT NULL,
    next_attempt_at    DATETIME(3)  NOT NULL,
    first_attempted_at DATETIME(3)  NULL,
    last_error_code    VARCHAR(100) NULL,
    sent_at            DATETIME(3)  NULL,
    CONSTRAINT ck_analytics_outbox_identifier CHECK ((user_id IS NULL) <> (device_id IS NULL))
);

CREATE INDEX idx_analytics_outbox_delivery ON analytics_outbox (delivery_status, next_attempt_at, id);
