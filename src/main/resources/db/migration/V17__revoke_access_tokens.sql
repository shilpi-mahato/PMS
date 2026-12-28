CREATE TABLE revoked_token (
    token_id VARCHAR(36) NOT NULL,
    expires_at_epoch BIGINT NOT NULL,
    PRIMARY KEY (token_id),
    INDEX ix_revoked_token_expiry (expires_at_epoch)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;
