CREATE TABLE blocked_users (
    user_id VARCHAR(64) PRIMARY KEY,
    reason VARCHAR(255) NOT NULL,
    blocked_at TIMESTAMP NOT NULL
);

CREATE TABLE event_log (
    id VARCHAR(36) PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL,
    routing_key VARCHAR(100) NOT NULL,
    direction VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    payload TEXT,
    occurred_at TIMESTAMP,
    processed_at TIMESTAMP
);
