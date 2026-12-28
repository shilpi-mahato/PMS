CREATE TABLE login_attempt (
    user_id BIGINT NOT NULL PRIMARY KEY,
    failed_attempts SMALLINT UNSIGNED NOT NULL,
    window_started_at DATETIME(6) NOT NULL,
    locked_until DATETIME(6),
    CONSTRAINT chk_login_attempt_failures
        CHECK (failed_attempts BETWEEN 1 AND 5),
    CONSTRAINT fk_login_attempt_user
        FOREIGN KEY (user_id)
            REFERENCES app_user (user_id)
            ON DELETE CASCADE
);
