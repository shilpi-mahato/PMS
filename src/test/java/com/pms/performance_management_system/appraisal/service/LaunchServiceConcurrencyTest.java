package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

class LaunchServiceConcurrencyTest {

    @Test
    void serializesConcurrentLaunchesAndOnlyLaunchesTheDraftOnce() throws Exception {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:concurrent-launch;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000", "sa", "");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        createSchema(jdbc);
        jdbc.sql("""
                INSERT INTO performance_cycle (
                    cycle_id, status, cycle_name, review_period_start, review_period_end,
                    goal_setting_end, self_review_end, l1_review_end, l2_review_end, l3_review_end
                ) VALUES (1, 'DRAFT', 'Annual', '2026-09-01', '2026-11-30',
                          '2027-01-05', '2027-01-10', '2027-01-15', '2027-01-20', '2027-01-25')
                """).update();
        jdbc.sql("INSERT INTO department (department_id) VALUES (1)").update();

        CountDownLatch firstPlanStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstPlan = new CountDownLatch(1);
        AtomicInteger planCalls = new AtomicInteger();
        Db db = new LaunchDb(jdbc, firstPlanStarted, releaseFirstPlan, planCalls);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.userId()).thenReturn(9L);
        LaunchService target = new LaunchService(
                db, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneId.of("Asia/Kolkata")));
        LaunchService service = transactionalProxy(target, dataSource);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> first = executor.submit(() -> {
                service.launch(1L);
                return true;
            });
            assertThat(firstPlanStarted.await(5, TimeUnit.SECONDS)).isTrue();
            Future<Boolean> second = executor.submit(() -> {
                try {
                    service.launch(1L);
                    return true;
                } catch (BusinessRuleException expected) {
                    return false;
                }
            });

            releaseFirstPlan.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isTrue();
            assertThat(second.get(10, TimeUnit.SECONDS)).isFalse();
            assertThat(jdbc.sql("SELECT status FROM performance_cycle WHERE cycle_id = 1")
                    .query(String.class).single()).isEqualTo("LAUNCHED");
        } finally {
            releaseFirstPlan.countDown();
            executor.shutdownNow();
        }
    }

    private static void createSchema(JdbcClient jdbc) {
        jdbc.sql("""
                CREATE TABLE performance_cycle (
                    cycle_id BIGINT PRIMARY KEY,
                    status VARCHAR(16) NOT NULL,
                    cycle_name VARCHAR(100) NOT NULL,
                    review_period_start DATE NOT NULL,
                    review_period_end DATE NOT NULL,
                    goal_setting_end DATE NOT NULL,
                    self_review_end DATE NOT NULL,
                    l1_review_end DATE NOT NULL,
                    l2_review_end DATE NOT NULL,
                    l3_review_end DATE NOT NULL,
                    launched_at TIMESTAMP,
                    version BIGINT NOT NULL DEFAULT 0,
                    modified_at TIMESTAMP,
                    modified_by BIGINT
                )
                """).update();
        jdbc.sql("CREATE TABLE department (department_id BIGINT PRIMARY KEY)").update();
    }

    private static LaunchService transactionalProxy(LaunchService target, DataSource dataSource) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new TransactionInterceptor(
                new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        return (LaunchService) proxyFactory.getProxy();
    }

    private static final class LaunchDb extends Db {
        private final CountDownLatch firstPlanStarted;
        private final CountDownLatch releaseFirstPlan;
        private final AtomicInteger planCalls;
        private final AtomicInteger insertedId = new AtomicInteger(100);

        private LaunchDb(
                JdbcClient jdbc,
                CountDownLatch firstPlanStarted,
                CountDownLatch releaseFirstPlan,
                AtomicInteger planCalls
        ) {
            super(jdbc);
            this.firstPlanStarted = firstPlanStarted;
            this.releaseFirstPlan = releaseFirstPlan;
            this.planCalls = planCalls;
        }

        @Override
        public List<Row> list(String sql, Object... args) {
            if (sql.contains("SELECT e.employee_id, e.employment_status")) {
                return List.of(
                        employeeStatus(20L, "ACTIVE", "EMPLOYEE"),
                        employeeStatus(21L, "ACTIVE", "MANAGER"),
                        employeeStatus(22L, "ACTIVE", "MANAGER"),
                        employeeStatus(23L, "ACTIVE", "DIRECTOR"));
            }
            if (sql.contains("FROM employee e") && sql.contains("e.date_of_joining")) {
                if (planCalls.getAndIncrement() == 0) {
                    firstPlanStarted.countDown();
                    try {
                        if (!releaseFirstPlan.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting to release launch plan");
                        }
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Launch plan interrupted", exception);
                    }
                }
                Map<String, Object> values = new HashMap<>();
                values.put("employee_id", 20L);
                values.put("employee_code", "E020");
                values.put("name", "Employee");
                values.put("department_id", 1L);
                values.put("designation_id", 2L);
                values.put("date_of_joining", LocalDate.of(2020, 1, 1));
                values.put("l1", 21L);
                values.put("l2", 22L);
                values.put("l3", null);
                return List.of(new Row(values));
            }
            if (sql.contains("FROM designation_category dc")) {
                return List.of(new Row(Map.of("weightage", BigDecimal.valueOf(100), "kpis", 1L)));
            }
            return super.list(sql, args);
        }

        @Override
        public int update(String sql, Object... args) {
            return sql.startsWith("UPDATE performance_cycle") ? super.update(sql, args) : 1;
        }

        @Override
        public long insert(String sql, Object... args) {
            return insertedId.incrementAndGet();
        }

        private static Row employeeStatus(long employeeId, String status, String designation) {
            return new Row(Map.of(
                    "employee_id", employeeId,
                    "employment_status", status,
                    "designation_code", designation));
        }
    }
}
