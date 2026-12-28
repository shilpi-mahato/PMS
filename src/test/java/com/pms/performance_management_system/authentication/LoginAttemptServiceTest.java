package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.authentication.LoginAttemptRepository.Attempt;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.exception_handling.TooManyAttemptsException;
import org.h2.jdbcx.JdbcDataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptServiceTest {

    private static final Instant START = Instant.parse("2026-12-23T10:00:00Z");

    @Test
    void locksAfterFiveFailures() {
        InMemoryRepository repository = new InMemoryRepository();
        LoginAttemptService service = service(Clock.fixed(START, ZoneOffset.UTC), repository);

        for (int i = 0; i < 4; i++) {
            service.recordFailure("hr");
        }
        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();

        service.recordFailure("HR");
        assertThatThrownBy(() -> service.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void lockoutExpiresAfterFifteenMinutes() {
        MutableClock clock = new MutableClock(START);
        LoginAttemptService service = service(clock, new InMemoryRepository());

        for (int i = 0; i < 5; i++) {
            service.recordFailure("hr");
        }
        assertThatThrownBy(() -> service.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);

        clock.advance(Duration.ofMinutes(15));
        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();
    }

    @Test
    void successfulLoginResetsFailureCounter() {
        InMemoryRepository repository = new InMemoryRepository();
        LoginAttemptService service = service(Clock.fixed(START, ZoneOffset.UTC), repository);

        for (int i = 0; i < 4; i++) {
            service.recordFailure("hr");
        }
        service.reset("hr");
        for (int i = 0; i < 4; i++) {
            service.recordFailure("hr");
        }

        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();
        service.recordFailure("hr");
        assertThatThrownBy(() -> service.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void usernamesAreTrackedCaseInsensitively() {
        LoginAttemptService service = service(
                Clock.fixed(START, ZoneOffset.UTC), new InMemoryRepository());

        service.recordFailure("HR");
        service.recordFailure("hr");
        service.recordFailure("Hr");
        service.recordFailure("hR");
        service.recordFailure("HR");

        assertThatThrownBy(() -> service.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void expiredFailureWindowStartsFresh() {
        MutableClock clock = new MutableClock(START);
        LoginAttemptService service = service(clock, new InMemoryRepository());

        for (int i = 0; i < 4; i++) {
            service.recordFailure("hr");
        }
        clock.advance(Duration.ofMinutes(15));

        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();
        service.recordFailure("hr");
        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();
    }

    @Test
    void differentServiceInstancesShareFailureState() {
        InMemoryRepository repository = new InMemoryRepository();
        LoginAttemptService first = service(Clock.fixed(START, ZoneOffset.UTC), repository);
        LoginAttemptService second = service(Clock.fixed(START, ZoneOffset.UTC), repository);

        for (int i = 0; i < 3; i++) {
            first.recordFailure("hr");
        }
        for (int i = 0; i < 2; i++) {
            second.recordFailure("hr");
        }

        assertThatThrownBy(() -> first.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void serializesConcurrentFailuresAcrossServiceInstances() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:login_attempt_" + UUID.randomUUID()
                + ";MODE=MYSQL;DB_CLOSE_DELAY=-1");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        jdbc.sql("SET LOCK_TIMEOUT 10000").update();
        jdbc.sql("""
                CREATE TABLE app_user (
                    user_id BIGINT PRIMARY KEY,
                    username VARCHAR(100) NOT NULL UNIQUE
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE login_attempt (
                    user_id BIGINT PRIMARY KEY,
                    failed_attempts SMALLINT NOT NULL,
                    window_started_at TIMESTAMP NOT NULL,
                    locked_until TIMESTAMP,
                    FOREIGN KEY (user_id) REFERENCES app_user (user_id)
                )
                """).update();
        jdbc.sql("INSERT INTO app_user (user_id, username) VALUES (1, 'hr')").update();

        JdbcLoginAttemptRepository repository = new JdbcLoginAttemptRepository(new Db(jdbc));
        Clock clock = Clock.fixed(START, ZoneOffset.UTC);
        LoginAttemptService first = service(clock, repository);
        LoginAttemptService second = service(clock, repository);
        TransactionTemplate transactions = new TransactionTemplate(
                new DataSourceTransactionManager(dataSource));

        int requests = 20;
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try {
            for (int i = 0; i < requests; i++) {
                LoginAttemptService instance = i % 2 == 0 ? first : second;
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    transactions.executeWithoutResult(
                            status -> instance.recordFailure("hr"));
                    return null;
                }));
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> result : results) {
                result.get(15, TimeUnit.SECONDS);
            }

            Integer failures = jdbc.sql(
                    "SELECT failed_attempts FROM login_attempt WHERE user_id = 1")
                    .query(Integer.class)
                    .single();
            assertThat(failures).isEqualTo(5);
            assertThatThrownBy(() -> transactions.executeWithoutResult(
                    status -> first.checkAllowed("hr")))
                    .isInstanceOf(TooManyAttemptsException.class);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void unknownUsernamesAreNotPersistedOrLocked() {
        InMemoryRepository repository = new InMemoryRepository();
        LoginAttemptService service = service(Clock.fixed(START, ZoneOffset.UTC), repository);

        for (int i = 0; i < 100; i++) {
            service.checkAllowed("unknown-" + i);
            service.recordFailure("unknown-" + i);
        }

        assertThat(repository.attemptCount()).isZero();
        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();
    }

    @Test
    void logsOnlyOneGenericWarningWhenAccountIsLocked() {
        LoginAttemptService service = service(
                Clock.fixed(START, ZoneOffset.UTC), new InMemoryRepository());
        String username = "sensitive-user@example.test";
        String password = "NeverLogThisPassword123!";
        Logger logger = (Logger) LoggerFactory.getLogger(LoginAttemptService.class);
        Level previousLevel = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.WARN);

        try {
            for (int i = 0; i < 4; i++) {
                service.recordFailure(username);
            }
            assertThat(appender.list).isEmpty();

            service.recordFailure(username);
            service.recordFailure(username);
            service.recordFailure(username);

            assertThat(appender.list).hasSize(1);
            String loggedMessages = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .reduce("", String::concat);
            assertThat(loggedMessages)
                    .contains("Login attempt threshold reached. Account temporarily locked.")
                    .doesNotContain(username)
                    .doesNotContain(password);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
            logger.setLevel(previousLevel);
        }
    }

    private static LoginAttemptService service(Clock clock, LoginAttemptRepository repository) {
        return new LoginAttemptService(repository, clock);
    }

    private static final class InMemoryRepository implements LoginAttemptRepository {
        private final Map<String, Long> userIds = Map.of(
                "hr", 1L,
                "employee", 2L,
                "sensitive-user@example.test", 3L);
        private final Map<Long, Attempt> attempts = new HashMap<>();

        @Override
        public synchronized Optional<Long> findUserIdForUpdate(String username) {
            return Optional.ofNullable(userIds.get(username.toLowerCase(Locale.ROOT)));
        }

        @Override
        public synchronized Optional<Attempt> findForUpdate(long userId) {
            return Optional.ofNullable(attempts.get(userId));
        }

        @Override
        public synchronized void create(long userId, Attempt attempt) {
            if (attempts.putIfAbsent(userId, attempt) != null) {
                throw new IllegalStateException("Attempt already exists");
            }
        }

        @Override
        public synchronized void update(long userId, Attempt attempt) {
            if (!attempts.containsKey(userId)) {
                throw new IllegalStateException("Attempt does not exist");
            }
            attempts.put(userId, attempt);
        }

        @Override
        public synchronized void delete(long userId) {
            attempts.remove(userId);
        }

        synchronized int attemptCount() {
            return attempts.size();
        }
    }

    private static final class MutableClock extends Clock {
        private Instant currentInstant;

        private MutableClock(Instant initialInstant) {
            currentInstant = initialInstant;
        }

        void advance(Duration duration) {
            currentInstant = currentInstant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(currentInstant, zone);
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }
    }
}
