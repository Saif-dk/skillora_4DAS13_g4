ALTER TABLE payments
    ALTER COLUMN course_id TYPE VARCHAR(128) USING course_id::text,
    ALTER COLUMN enrollment_id TYPE VARCHAR(128) USING enrollment_id::text,
    ADD COLUMN idempotency_key VARCHAR(128),
    ADD COLUMN request_fingerprint VARCHAR(64),
    ADD COLUMN checkout_url VARCHAR(1000);

CREATE UNIQUE INDEX uq_payments_student_idempotency
    ON payments (student_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE outbox_events (
    id               UUID PRIMARY KEY,
    event_type       VARCHAR(100) NOT NULL,
    routing_key      VARCHAR(150) NOT NULL,
    payload          TEXT NOT NULL,
    correlation_id   VARCHAR(128) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    published_at     TIMESTAMPTZ,
    next_attempt_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts         INTEGER NOT NULL DEFAULT 0,
    last_error       VARCHAR(1000)
);

CREATE INDEX idx_outbox_events_due
    ON outbox_events (next_attempt_at, created_at)
    WHERE published_at IS NULL;

CREATE TABLE processed_events (
    event_id       UUID NOT NULL,
    consumer       VARCHAR(100) NOT NULL,
    processed_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (event_id, consumer)
);
