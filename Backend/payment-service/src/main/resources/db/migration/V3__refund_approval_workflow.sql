ALTER TABLE refunds RENAME COLUMN requested_by TO decided_by;

ALTER TABLE refunds
    ADD COLUMN requested_by VARCHAR(64) NOT NULL DEFAULT 'legacy',
    ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    ADD COLUMN requested_at TIMESTAMPTZ,
    ADD COLUMN decision_reason VARCHAR(500),
    ADD COLUMN decided_at TIMESTAMPTZ;

UPDATE refunds
SET requested_at = refund_date,
    decided_at = refund_date;

ALTER TABLE refunds
    ALTER COLUMN requested_at SET NOT NULL,
    ALTER COLUMN decided_by DROP NOT NULL,
    ALTER COLUMN refund_date DROP NOT NULL;

CREATE INDEX idx_refunds_status_requested_at ON refunds (status, requested_at DESC);
