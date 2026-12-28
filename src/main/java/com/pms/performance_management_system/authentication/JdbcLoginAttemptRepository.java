package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JdbcLoginAttemptRepository implements LoginAttemptRepository {

    private final Db db;

    @Override
    public Optional<Long> findUserIdForUpdate(String username) {
        Optional<Long> userId = db.find("""
                SELECT user_id
                FROM app_user
                WHERE username = ?
                """, username)
                .map(row -> row.id("user_id"));
        return userId.flatMap(id -> db.find("""
                SELECT user_id
                FROM app_user
                WHERE user_id = ?
                FOR UPDATE
                """, id).map(row -> row.id("user_id")));
    }

    @Override
    public Optional<Attempt> findForUpdate(long userId) {
        return db.find("""
                SELECT failed_attempts, window_started_at, locked_until
                FROM login_attempt
                WHERE user_id = ?
                FOR UPDATE
                """, userId)
                .map(this::toAttempt);
    }

    @Override
    public void create(long userId, Attempt attempt) {
        db.update("""
                INSERT INTO login_attempt
                    (user_id, failed_attempts, window_started_at, locked_until)
                VALUES (?, ?, ?, ?)
                """, userId, attempt.failures(), attempt.windowStartedAt(), attempt.lockedUntil());
    }

    @Override
    public void update(long userId, Attempt attempt) {
        int updated = db.update("""
                UPDATE login_attempt
                SET failed_attempts = ?, window_started_at = ?, locked_until = ?
                WHERE user_id = ?
                """, attempt.failures(), attempt.windowStartedAt(), attempt.lockedUntil(), userId);
        if (updated != 1) {
            throw new IllegalStateException("Login attempt state disappeared while the account was locked");
        }
    }

    @Override
    public void delete(long userId) {
        db.update("DELETE FROM login_attempt WHERE user_id = ?", userId);
    }

    private Attempt toAttempt(Row row) {
        return new Attempt(
                Math.toIntExact(row.num("failed_attempts")),
                row.dateTime("window_started_at"),
                row.dateTime("locked_until")
        );
    }
}
