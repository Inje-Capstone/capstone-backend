CREATE TABLE IF NOT EXISTS injecapstone.ticket_submissions (
                                                               id BIGINT NOT NULL AUTO_INCREMENT,
                                                               user_id BIGINT NOT NULL,
                                                               week_start DATE NOT NULL,
                                                               image_key VARCHAR(80) NOT NULL,
    image_type VARCHAR(16) NOT NULL,
    image_hash VARCHAR(64) NOT NULL,
    verified_code_hash VARCHAR(64) NULL,
    status VARCHAR(16) NOT NULL,
    submitted_at_utc DATETIME(6) NOT NULL,
    reviewed_at_utc DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_user_image (user_id, image_hash),
    UNIQUE KEY uk_ticket_verified_code (verified_code_hash),
    KEY idx_ticket_user_week_status (user_id, week_start, status),
    KEY idx_ticket_review_queue (status, id),
    CONSTRAINT fk_ticket_submissions_user
    FOREIGN KEY (user_id) REFERENCES injecapstone.users (id)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS injecapstone.ticket_image_deletions (
                                                                   image_key VARCHAR(80) NOT NULL,
    next_attempt_at_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (image_key),
    KEY idx_ticket_image_deletions_due (next_attempt_at_utc)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;