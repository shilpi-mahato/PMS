package com.pms.performance_management_system.authentication;

import java.time.LocalDateTime;
import java.util.Optional;

public interface LoginAttemptRepository {

    record Attempt(int failures, LocalDateTime windowStartedAt, LocalDateTime lockedUntil) {
    }

    Optional<Long> findUserIdForUpdate(String username);

    Optional<Attempt> findForUpdate(long userId);

    void create(long userId, Attempt attempt);

    void update(long userId, Attempt attempt);

    void delete(long userId);
}
