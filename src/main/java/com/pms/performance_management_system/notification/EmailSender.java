package com.pms.performance_management_system.notification;


import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Sends queued emails, up to three attempts each. SKIP LOCKED lets several app instances share the queue. */
@Slf4j
@Component
public class EmailSender {

    private static final int BATCH = 50;

    private final Db db;
    private final ObjectProvider<JavaMailSender> mail;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final boolean enabled;
    private final String from;

    public EmailSender(Db db, ObjectProvider<JavaMailSender> mail, TransactionTemplate transaction, Clock clock,
                       @Value("${app.mail.enabled:false}") boolean enabled,
                       @Value("${app.mail.from:no-reply@example.com}") String from) {
        this.db = db;
        this.mail = mail;
        this.transaction = transaction;
        this.clock = clock;
        this.enabled = enabled;
        this.from = from;
    }

    @Scheduled(fixedDelayString = "${app.mail.poll-ms:60000}")
    public void sendPending() {
        if (!enabled) {
            return;
        }
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null) {
            log.warn("app.mail.enabled is true but no mail server is configured");
            return;
        }
        for (int i = 0; i < BATCH; i++) {
            if (!Boolean.TRUE.equals(transaction.execute(status -> sendOne(sender)))) {
                return;
            }
        }
    }

    private boolean sendOne(JavaMailSender sender) {
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<Row> next = db.find("""
                SELECT * FROM notification_log
                WHERE channel = 'EMAIL' AND status IN ('PENDING', 'RETRY_PENDING')
                  AND (next_attempt_at IS NULL OR next_attempt_at <= ?)
                ORDER BY notification_log_id LIMIT 1 FOR UPDATE SKIP LOCKED""", now);
        if (next.isEmpty()) {
            return false;
        }
        Row n = next.get();
        long attempt = n.num("attempt_count") + 1;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(n.str("recipient_address"));
        message.setSubject(n.str("subject"));
        message.setText(n.str("message"));
        try {
            sender.send(message);
            db.update("""
                    UPDATE notification_log SET status = 'SENT', attempt_count = ?, last_attempt_at = ?, sent_at = ?,
                        next_attempt_at = NULL, last_error = NULL WHERE notification_log_id = ?""",
                    attempt, now, now, n.num("notification_log_id"));
        } catch (MailException ex) {
            boolean retry = attempt < 3;
            db.update("""
                    UPDATE notification_log SET status = ?, attempt_count = ?, last_attempt_at = ?,
                        next_attempt_at = ?, last_error = ? WHERE notification_log_id = ?""",
                    retry ? "RETRY_PENDING" : "FAILED", attempt, now, retry ? now.plusMinutes(5) : null,
                    ex.getClass().getSimpleName(), n.num("notification_log_id"));
            log.warn("Email delivery failed for notification {}", n.num("notification_log_id"));
        }
        return true;
    }
}

