package com.pms.performance_management_system.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JdbcLoginAttemptRepositoryTest {

    @Test
    void shouldResolveAndLockTheUserBeforeReturningItsId() {
        Db db = mock(Db.class);
        when(db.find(contains("WHERE username = ?"), eq("employee")))
                .thenReturn(Optional.of(new Row(Map.of("user_id", 7L))));
        when(db.find(contains("FOR UPDATE"), eq(7L)))
                .thenReturn(Optional.of(new Row(Map.of("user_id", 7L))));

        assertThat(new JdbcLoginAttemptRepository(db).findUserIdForUpdate("employee"))
                .contains(7L);
    }

    @Test
    void shouldReturnNoUserWithoutLockingWhenUsernameDoesNotExist() {
        Db db = mock(Db.class);
        when(db.find(contains("WHERE username = ?"), eq("unknown")))
                .thenReturn(Optional.empty());

        assertThat(new JdbcLoginAttemptRepository(db).findUserIdForUpdate("unknown")).isEmpty();
        verify(db).find(contains("WHERE username = ?"), eq("unknown"));
    }

    @Test
    void shouldMapAttemptDatesAndUpdateState() {
        Db db = mock(Db.class);
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime lockedUntil = start.plusMinutes(15);
        when(db.find(contains("FROM login_attempt"), eq(7L))).thenReturn(Optional.of(new Row(Map.of(
                "failed_attempts", 5,
                "window_started_at", start,
                "locked_until", lockedUntil
        ))));
        when(db.update(contains("UPDATE login_attempt"), any(Object[].class))).thenReturn(1);
        JdbcLoginAttemptRepository repository = new JdbcLoginAttemptRepository(db);

        assertThat(repository.findForUpdate(7L))
                .contains(new LoginAttemptRepository.Attempt(5, start, lockedUntil));
        repository.update(7L, new LoginAttemptRepository.Attempt(0, start, null));

        verify(db).update(contains("UPDATE login_attempt"), eq(0), eq(start), eq(null), eq(7L));
    }

    @Test
    void shouldFailWhenLockedAttemptStateDisappearsDuringUpdate() {
        Db db = mock(Db.class);
        when(db.update(contains("UPDATE login_attempt"), any(Object[].class))).thenReturn(0);

        assertThatThrownBy(() -> new JdbcLoginAttemptRepository(db).update(
                7L, new LoginAttemptRepository.Attempt(1, LocalDateTime.now(), null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("disappeared");
    }
}
