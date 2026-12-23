package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.exception_handling.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** In memory, so it covers one server only. */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private record Attempt(int failures, Instant lastFailure) {
    }

    private final Clock clock;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public void checkAllowed(String username) {
        Attempt a = attempts.get(key(username));
        if (a == null) {
            return;
        }
        if (clock.instant().isAfter(a.lastFailure().plus(LOCK_TIME))) {
            attempts.remove(key(username));
        } else if (a.failures() >= MAX_FAILURES) {
            throw new TooManyAttemptsException();
        }
    }

    public void recordFailure(String username) {
        attempts.merge(key(username), new Attempt(1, clock.instant()),
                (old, first) -> new Attempt(old.failures() + 1, first.lastFailure()));
    }

    public void reset(String username) {
        attempts.remove(key(username));
    }

    private String key(String username) {
        return username.toLowerCase();
    }
}