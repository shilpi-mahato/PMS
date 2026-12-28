package com.pms.performance_management_system.notification;


import com.pms.performance_management_system.common.Db.Db;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Transactional outbox: notifications are saved with the business change and sent later,
 * so a mail server outage never rolls back or blocks a submission.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final Db db;

    /** dedupeKey makes the call idempotent: the same key is stored only once. */
    public void notify(long employeeId, String type, String subject, String message,
                       Long cycleId, Long employeeCycleId, String dedupeKey) {
        db.find("""
                SELECT u.user_id, e.email FROM employee e
                LEFT JOIN app_user u ON u.employee_id = e.employee_id
                WHERE e.employee_id = ?""", employeeId).ifPresent(to -> {
            if (to.id("user_id") != null) {
                db.update("""
                        INSERT INTO notification_log (recipient_user_id, cycle_id, employee_cycle_id,
                            notification_type, channel, subject, message, status, sent_at, dedupe_key)
                        VALUES (?, ?, ?, ?, 'IN_APP', ?, ?, 'SENT', CURRENT_TIMESTAMP(6), ?)
                        ON DUPLICATE KEY UPDATE notification_log_id = notification_log_id""",
                        to.id("user_id"), cycleId, employeeCycleId, type, subject, message, dedupeKey + ":APP");
            }
            db.update("""
                    INSERT INTO notification_log (recipient_user_id, recipient_address, cycle_id,
                        employee_cycle_id, notification_type, channel, subject, message, dedupe_key)
                    VALUES (?, ?, ?, ?, ?, 'EMAIL', ?, ?, ?)
                    ON DUPLICATE KEY UPDATE notification_log_id = notification_log_id""",
                    to.id("user_id"), to.str("email"), cycleId, employeeCycleId, type, subject, message,
                    dedupeKey + ":MAIL");
        });
    }

    public void notifyHr(String type, String subject, String message, Long cycleId, Long employeeCycleId,
                         String dedupeKey) {
        db.list("""
                SELECT m.employee_id FROM employee_role_mapping m
                JOIN role_master r ON r.role_id = m.role_id
                WHERE r.role_code = 'HR_ADMIN' AND m.is_active = TRUE""")
                .forEach(hr -> notify(hr.num("employee_id"), type, subject, message, cycleId, employeeCycleId,
                        dedupeKey + ":" + hr.num("employee_id")));
    }
}
