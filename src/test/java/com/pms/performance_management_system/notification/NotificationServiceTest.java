package com.pms.performance_management_system.notification;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    @Test
    void shouldQueueInAppAndEmailNotificationsWithDistinctDedupeKeys() {
        Db db = mock(Db.class);
        when(db.find(contains("SELECT u.user_id"), eq(7L))).thenReturn(Optional.of(new Row(Map.of(
                "user_id", 13L,
                "email", "reviewer@example.test"
        ))));

        new NotificationService(db).notify(
                7L, "REVIEW_PENDING", "Review waiting", "Please complete the review.",
                5L, 17L, "PENDING:17:L1:2");

        verify(db).update(contains("'IN_APP'"), eq(13L), eq(5L), eq(17L), eq("REVIEW_PENDING"),
                eq("Review waiting"), eq("Please complete the review."), eq("PENDING:17:L1:2:APP"));
        verify(db).update(contains("'EMAIL'"), eq(13L), eq("reviewer@example.test"), eq(5L), eq(17L),
                eq("REVIEW_PENDING"), eq("Review waiting"), eq("Please complete the review."),
                eq("PENDING:17:L1:2:MAIL"));
    }

    @Test
    void shouldNotQueueNotificationsWhenEmployeeDoesNotExist() {
        Db db = mock(Db.class);
        when(db.find(contains("SELECT u.user_id"), eq(999L))).thenReturn(Optional.empty());

        new NotificationService(db).notify(999L, "REMINDER", "Reminder", "Message", null, null, "KEY");

        verify(db, never()).update(contains("INSERT INTO notification_log"), org.mockito.ArgumentMatchers.any());
    }
}
