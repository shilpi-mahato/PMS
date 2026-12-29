package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

class CycleOperationsConcurrencyTest {

    @Test
    void serializesConcurrentReopenRequestsForTheSameEmployeeCycle() throws Exception {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:concurrent-reopen;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000", "sa", "");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        createSchema(jdbc);
        LocalDate today = LocalDate.now();
        jdbc.sql("""
                INSERT INTO performance_cycle (
                    cycle_id, status, cycle_name, goal_setting_end, self_review_end,
                    l1_review_end, l2_review_end, l3_review_end
                ) VALUES (5, 'LAUNCHED', 'Annual', ?, ?, ?, ?, ?)
                """).params(today.minusDays(5), today.minusDays(1), today.plusDays(2),
                today.plusDays(7), today.plusDays(12)).update();
        jdbc.sql("""
                INSERT INTO employee (employee_id, employee_code, first_name, last_name, employment_status)
                VALUES (7, 'E007', 'Example', 'Employee', 'ACTIVE')
                """).update();
        jdbc.sql("""
                INSERT INTO employee_cycle (
                    employee_cycle_id, cycle_id, employee_id, progress_status, l1_reviewer_id
                ) VALUES (12, 5, 7, 'SELF_SUBMITTED', 8)
                """).update();
        jdbc.sql("""
                INSERT INTO evaluation (evaluation_id, employee_cycle_id, evaluation_type, status)
                VALUES (33, 12, 'L1', 'SUBMITTED')
                """).update();

        Db db = new Db(jdbc);
        CountDownLatch firstLockAcquired = new CountDownLatch(1);
        CountDownLatch releaseFirstLock = new CountDownLatch(1);
        EmployeeCycles employeeCycles = new BlockingEmployeeCycles(
                db, jdbc, firstLockAcquired, releaseFirstLock);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService target = new CycleOperationsService(
                db, employeeCycles, new ReleaseReadiness(db), currentUser,
                mock(NotificationService.class), audit, Clock.systemDefaultZone());
        CycleOperationsService service = transactionalProxy(target, dataSource);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        LocalDate reopenedDeadline = today.plusDays(1);

        try {
            Future<Boolean> first = executor.submit(() -> {
                service.reopen(12L, Stage.L1, "Correction", reopenedDeadline);
                return true;
            });
            boolean lockReached = firstLockAcquired.await(5, TimeUnit.SECONDS);
            if (!lockReached) {
                first.get(1, TimeUnit.SECONDS);
            }
            assertThat(lockReached).isTrue();
            Future<Boolean> second = executor.submit(() -> {
                try {
                    service.reopen(12L, Stage.L1, "Correction", reopenedDeadline);
                    return true;
                } catch (BusinessRuleException expected) {
                    return false;
                }
            });

            releaseFirstLock.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isTrue();
            assertThat(second.get(10, TimeUnit.SECONDS)).isFalse();
            assertThat(jdbc.sql("SELECT status FROM evaluation WHERE evaluation_id = 33")
                    .query(String.class).single()).isEqualTo("DRAFT");
            verify(audit, times(1)).record("EMPLOYEE_CYCLE", 12L, "REOPEN", 9L,
                    "L1 until " + reopenedDeadline + ": Correction");
        } finally {
            releaseFirstLock.countDown();
            executor.shutdownNow();
        }
    }

    private static void createSchema(JdbcClient jdbc) {
        jdbc.sql("""
                CREATE TABLE performance_cycle (
                    cycle_id BIGINT PRIMARY KEY,
                    status VARCHAR(16) NOT NULL,
                    cycle_name VARCHAR(100) NOT NULL,
                    goal_setting_end DATE NOT NULL,
                    self_review_end DATE NOT NULL,
                    l1_review_end DATE NOT NULL,
                    l2_review_end DATE NOT NULL,
                    l3_review_end DATE NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE employee (
                    employee_id BIGINT PRIMARY KEY,
                    employee_code VARCHAR(30) NOT NULL,
                    first_name VARCHAR(100) NOT NULL,
                    last_name VARCHAR(100) NOT NULL,
                    employment_status VARCHAR(20) NOT NULL
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE employee_cycle (
                    employee_cycle_id BIGINT PRIMARY KEY,
                    cycle_id BIGINT NOT NULL,
                    employee_id BIGINT NOT NULL,
                    progress_status VARCHAR(20) NOT NULL,
                    l1_reviewer_id BIGINT NOT NULL,
                    removed_at TIMESTAMP,
                    final_rating DECIMAL(4,2),
                    version BIGINT NOT NULL DEFAULT 0,
                    modified_at TIMESTAMP,
                    modified_by BIGINT
                )
                """).update();
        jdbc.sql("""
                CREATE TABLE evaluation (
                    evaluation_id BIGINT PRIMARY KEY,
                    employee_cycle_id BIGINT NOT NULL,
                    evaluation_type VARCHAR(20) NOT NULL,
                    status VARCHAR(20) NOT NULL,
                    submitted_at TIMESTAMP,
                    overall_score DECIMAL(4,2),
                    auto_submitted BOOLEAN NOT NULL DEFAULT FALSE,
                    due_date_override DATE,
                    version BIGINT NOT NULL DEFAULT 0,
                    modified_at TIMESTAMP,
                    modified_by BIGINT
                )
                """).update();
    }

    private static CycleOperationsService transactionalProxy(
            CycleOperationsService target,
            DataSource dataSource
    ) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new TransactionInterceptor(
                new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        return (CycleOperationsService) proxyFactory.getProxy();
    }

    private static final class BlockingEmployeeCycles extends EmployeeCycles {
        private final JdbcClient jdbc;
        private final CountDownLatch firstLockAcquired;
        private final CountDownLatch releaseFirstLock;
        private final AtomicBoolean first = new AtomicBoolean(true);

        private BlockingEmployeeCycles(
                Db db,
                JdbcClient jdbc,
                CountDownLatch firstLockAcquired,
                CountDownLatch releaseFirstLock
        ) {
            super(db);
            this.jdbc = jdbc;
            this.firstLockAcquired = firstLockAcquired;
            this.releaseFirstLock = releaseFirstLock;
        }

        @Override
        public Row lock(long employeeCycleId) {
            jdbc.sql("SELECT employee_cycle_id FROM employee_cycle WHERE employee_cycle_id = ? FOR UPDATE")
                    .param(employeeCycleId).query(Long.class).list();
            Row row = get(employeeCycleId);
            if (first.compareAndSet(true, false)) {
                firstLockAcquired.countDown();
                try {
                    if (!releaseFirstLock.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to release reopen lock");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Reopen lock interrupted", exception);
                }
            }
            return row;
        }
    }
}
