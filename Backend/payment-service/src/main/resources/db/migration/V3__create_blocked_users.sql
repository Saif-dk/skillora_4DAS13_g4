CREATE TABLE blocked_users (
    user_id VARCHAR(64) PRIMARY KEY,
    reason VARCHAR(255) NOT NULL,
    blocked_at TIMESTAMP WITH TIME ZONE NOT NULL
);
