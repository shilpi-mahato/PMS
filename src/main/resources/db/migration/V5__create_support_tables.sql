
-- ============================================================
-- V5: SUPPORT TABLES
-- Tables: audit_log, notification_log
--
-- Database rules:
--   * Valid notification channels, statuses and attempt counts.
--   * Notification status, attempts and timestamps must agree.
--   * IN_APP notifications have a user recipient and no email
--     delivery fields.
--   * EMAIL notifications require a recipient address.
--   * Duplicate notifications are prevented by dedupe_key.
--   * Employee-cycle and cycle references must match.
--
-- Service rules:
--   * Audit rows are append-only.
--   * Retry scheduling and permanent-error handling.
--   * HR resend resets FAILED notifications to PENDING.
--   * Notification deduplication key generation.
-- ============================================================


-- ============================================================
-- 1. AUDIT LOG
-- ============================================================

CREATE TABLE audit_log (
                           audit_log_id BIGINT NOT NULL AUTO_INCREMENT,

                           entity_type VARCHAR(50) NOT NULL,
                           entity_id BIGINT NOT NULL,

                           action VARCHAR(50) NOT NULL,

                           old_values JSON,
                           new_values JSON,

                           performed_by BIGINT,
                           performed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

                           ip_address VARCHAR(45),
                           description VARCHAR(1000),

                           PRIMARY KEY (audit_log_id),

                           CONSTRAINT chk_audit_entity_type
                               CHECK (CHAR_LENGTH(TRIM(entity_type)) > 0),

                           CONSTRAINT chk_audit_entity_id
                               CHECK (entity_id > 0),

                           CONSTRAINT chk_audit_action
                               CHECK (CHAR_LENGTH(TRIM(action)) > 0),

                           CONSTRAINT fk_audit_log_performed_by
                               FOREIGN KEY (performed_by)
                                   REFERENCES app_user (user_id)
                                   ON DELETE RESTRICT
                                   ON UPDATE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- ============================================================
-- 2. EMPLOYEE CYCLE COMPOSITE UNIQUE KEY
--
-- Allows notification_log to enforce that employee_cycle_id
-- and cycle_id belong together.
-- ============================================================

ALTER TABLE employee_cycle
    ADD CONSTRAINT uk_employee_cycle_id_cycle
        UNIQUE (employee_cycle_id, cycle_id);


-- ============================================================
-- 3. NOTIFICATION LOG
-- ============================================================

CREATE TABLE notification_log (
                                  notification_log_id BIGINT NOT NULL AUTO_INCREMENT,

                                  recipient_user_id BIGINT,
                                  recipient_address VARCHAR(320),

                                  cycle_id BIGINT,
                                  employee_cycle_id BIGINT,

                                  notification_type VARCHAR(100) NOT NULL,
                                  channel VARCHAR(20) NOT NULL,

                                  subject VARCHAR(255),
                                  message TEXT NOT NULL,

                                  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                                  attempt_count TINYINT UNSIGNED NOT NULL DEFAULT 0,

                                  last_attempt_at DATETIME(6),
                                  next_attempt_at DATETIME(6),
                                  sent_at DATETIME(6),
                                  last_error VARCHAR(2000),

                                  read_at DATETIME(6),

                                  dedupe_key VARCHAR(200),

                                  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                  created_by BIGINT,

                                  modified_at DATETIME(6),
                                  modified_by BIGINT,

                                  PRIMARY KEY (notification_log_id),

                                  CONSTRAINT uk_notification_dedupe
                                      UNIQUE (dedupe_key),

                                  CONSTRAINT chk_notification_type
                                      CHECK (CHAR_LENGTH(TRIM(notification_type)) > 0),

                                  CONSTRAINT chk_notification_message
                                      CHECK (CHAR_LENGTH(TRIM(message)) > 0),

                                  CONSTRAINT chk_notification_channel
                                      CHECK (channel IN ('EMAIL', 'IN_APP')),

                                  CONSTRAINT chk_notification_status
                                      CHECK (
                                          status IN ('PENDING', 'RETRY_PENDING', 'SENT', 'FAILED')
                                          ),

                                  CONSTRAINT chk_notification_attempt_count
                                      CHECK (attempt_count <= 3),

    -- EMAIL requires an address.
    -- IN_APP requires a user and must not have an email address.
                                  CONSTRAINT chk_notification_recipient
                                      CHECK (
                                          (
                                              channel = 'EMAIL'
                                                  AND recipient_address IS NOT NULL
                                                  AND CHAR_LENGTH(TRIM(recipient_address)) > 0
                                              )
                                              OR
                                          (
                                              channel = 'IN_APP'
                                                  AND recipient_user_id IS NOT NULL
                                                  AND recipient_address IS NULL
                                              )
                                          ),

    -- IN_APP notifications do not use the email delivery worker.
                                  CONSTRAINT chk_notification_in_app_delivery
                                      CHECK (
                                          channel = 'EMAIL'
                                              OR (
                                              status = 'SENT'
                                                  AND attempt_count = 0
                                                  AND last_attempt_at IS NULL
                                                  AND next_attempt_at IS NULL
                                                  AND last_error IS NULL
                                              )
                                          ),

    -- Only IN_APP notifications can be marked as read.
                                  CONSTRAINT chk_notification_read
                                      CHECK (
                                          channel = 'IN_APP'
                                              OR read_at IS NULL
                                          ),

    -- Attempt count and last attempt timestamp must agree.
                                  CONSTRAINT chk_notification_attempt_timestamp
                                      CHECK (
                                          (
                                              attempt_count = 0
                                                  AND last_attempt_at IS NULL
                                              )
                                              OR
                                          (
                                              attempt_count > 0
                                                  AND last_attempt_at IS NOT NULL
                                              )
                                          ),

    -- A retry must be scheduled after the failed attempt.
                                  CONSTRAINT chk_notification_retry_time
                                      CHECK (
                                          status <> 'RETRY_PENDING'
                                              OR next_attempt_at > last_attempt_at
                                          ),

    -- Delivery state must agree with attempt count and timestamps.
                                  CONSTRAINT chk_notification_delivery_status
                                      CHECK (
                                          (
                                              status = 'PENDING'
                                                  AND channel = 'EMAIL'
                                                  AND attempt_count = 0
                                                  AND next_attempt_at IS NULL
                                                  AND sent_at IS NULL
                                                  AND last_error IS NULL
                                              )
                                              OR
                                          (
                                              status = 'RETRY_PENDING'
                                                  AND channel = 'EMAIL'
                                                  AND attempt_count BETWEEN 1 AND 2
                                                  AND next_attempt_at IS NOT NULL
                                                  AND sent_at IS NULL
                                                  AND last_error IS NOT NULL
                                                  AND CHAR_LENGTH(TRIM(last_error)) > 0
                                              )
                                              OR
                                          (
                                              status = 'SENT'
                                                  AND next_attempt_at IS NULL
                                                  AND sent_at IS NOT NULL
                                                  AND last_error IS NULL
                                                  AND (
                                                  (
                                                      channel = 'EMAIL'
                                                          AND attempt_count BETWEEN 1 AND 3
                                                          AND sent_at >= last_attempt_at
                                                      )
                                                      OR
                                                  (
                                                      channel = 'IN_APP'
                                                          AND attempt_count = 0
                                                      )
                                                  )
                                              )
                                              OR
                                          (
                                              status = 'FAILED'
                                                  AND channel = 'EMAIL'
                                                  AND attempt_count BETWEEN 1 AND 3
                                                  AND next_attempt_at IS NULL
                                                  AND sent_at IS NULL
                                                  AND last_error IS NOT NULL
                                                  AND CHAR_LENGTH(TRIM(last_error)) > 0
                                              )
                                          ),

    -- An employee_cycle notification must identify its parent cycle.
                                  CONSTRAINT chk_notification_cycle_reference
                                      CHECK (
                                          employee_cycle_id IS NULL
                                              OR cycle_id IS NOT NULL
                                          ),

                                  CONSTRAINT fk_notification_recipient_user
                                      FOREIGN KEY (recipient_user_id)
                                          REFERENCES app_user (user_id)
                                          ON DELETE RESTRICT
                                          ON UPDATE RESTRICT,

                                  CONSTRAINT fk_notification_cycle
                                      FOREIGN KEY (cycle_id)
                                          REFERENCES performance_cycle (cycle_id)
                                          ON DELETE RESTRICT
                                          ON UPDATE RESTRICT,

    -- Both IDs must belong together.
                                  CONSTRAINT fk_notification_employee_cycle
                                      FOREIGN KEY (employee_cycle_id, cycle_id)
                                          REFERENCES employee_cycle (employee_cycle_id, cycle_id)
                                          ON DELETE RESTRICT
                                          ON UPDATE RESTRICT,

                                  CONSTRAINT fk_notification_created_by
                                      FOREIGN KEY (created_by)
                                          REFERENCES app_user (user_id)
                                          ON DELETE RESTRICT
                                          ON UPDATE RESTRICT,

                                  CONSTRAINT fk_notification_modified_by
                                      FOREIGN KEY (modified_by)
                                          REFERENCES app_user (user_id)
                                          ON DELETE RESTRICT
                                          ON UPDATE RESTRICT

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;


-- ============================================================
-- 4. INDEXES
-- ============================================================

-- Change history for one record.
CREATE INDEX idx_audit_log_entity
    ON audit_log (entity_type, entity_id, performed_at);

-- Audit history by date.
CREATE INDEX idx_audit_log_performed_at
    ON audit_log (performed_at);

-- Worker queue: pending and retry notifications.
CREATE INDEX idx_notification_queue
    ON notification_log (status, next_attempt_at);

-- User inbox and unread notification count.
CREATE INDEX idx_notification_inbox
    ON notification_log (recipient_user_id, channel, read_at);

-- HR: notifications for a particular cycle and status.
CREATE INDEX idx_notification_cycle_status
    ON notification_log (cycle_id, status);
