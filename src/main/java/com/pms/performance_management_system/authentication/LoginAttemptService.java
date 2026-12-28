
package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.exception_handling.TooManyAttemptsException;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private final LoginAttemptRepository repository;
    private final Clock clock;

    @Transactional
    public void checkAllowed(String username) {
        String normalizedUsername = validateUsername(username);
        Optional<Long> userId = findUserId(normalizedUsername);
        if (userId.isEmpty()) {
            return;
        }

        Optional<LoginAttemptRepository.Attempt> state = repository.findForUpdate(userId.get());
        if (state.isEmpty()) {
            return;
        }

        LoginAttemptRepository.Attempt attempt = state.get();
        LocalDateTime now = now();
        if (attempt.lockedUntil() != null) {
            if (now.isBefore(attempt.lockedUntil())) {
                throw new TooManyAttemptsException();
            }
            repository.delete(userId.get());
        } else if (!now.isBefore(attempt.windowStartedAt().plus(FAILURE_WINDOW))) {
            repository.delete(userId.get());
        }
    }

    @Transactional
    public void recordFailure(String username) {
        String normalizedUsername = validateUsername(username);
        Optional<Long> userId = findUserId(normalizedUsername);
        if (userId.isEmpty()) {
            return;
        }

        long id = userId.get();
        LocalDateTime now = now();
        Optional<LoginAttemptRepository.Attempt> existing = repository.findForUpdate(id);
        if (existing.isEmpty()) {
            repository.create(id, new LoginAttemptRepository.Attempt(1, now, null));
            return;
        }

        LoginAttemptRepository.Attempt current = existing.get();
        if (current.lockedUntil() != null && now.isBefore(current.lockedUntil())) {
            return;
        }

        if (current.lockedUntil() != null
                || !now.isBefore(current.windowStartedAt().plus(FAILURE_WINDOW))) {
            repository.update(id, new LoginAttemptRepository.Attempt(1, now, null));
            return;
        }

        int failures = current.failures() + 1;
        LocalDateTime lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCK_TIME) : null;

        if (lockedUntil != null) {
            log.warn("Login attempt threshold reached. Account temporarily locked.");
        }

        repository.update(id, new LoginAttemptRepository.Attempt(
                failures,
                current.windowStartedAt(),
                lockedUntil
        ));
    }

    @Transactional
    public void reset(String username) {
        Optional<Long> userId = findUserId(validateUsername(username));
        if (userId.isPresent()) {
            repository.delete(userId.get());
        }
    }

    private Optional<Long> findUserId(String normalizedUsername) {
        return repository.findUserIdForUpdate(normalizedUsername);
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    private String validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
        return username.strip();
    }
}
