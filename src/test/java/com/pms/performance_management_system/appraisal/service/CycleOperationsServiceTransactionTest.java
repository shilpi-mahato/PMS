package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

class CycleOperationsServiceTransactionTest {

    @Test
    void rollsBackCycleDeadlinesWhenPerEmployeeDeadlineSynchronizationFails() {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:cycle-extension-rollback;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        jdbc.sql("""
                CREATE TABLE performance_cycle (
                    cycle_id BIGINT PRIMARY KEY,
                    status VARCHAR(16) NOT NULL,
                    goal_setting_end DATE NOT NULL,
                    self_review_end DATE NOT NULL,
                    l1_review_end DATE NOT NULL,
                    l2_review_end DATE NOT NULL,
                    l3_review_end DATE NOT NULL,
                    version BIGINT NOT NULL DEFAULT 0,
                    modified_at TIMESTAMP,
                    modified_by BIGINT
                )
                """).update();

        LocalDate goal = LocalDate.of(2026, 12, 30);
        LocalDate self = LocalDate.of(2027, 1, 4);
        LocalDate l1 = LocalDate.of(2027, 1, 9);
        LocalDate l2 = LocalDate.of(2027, 1, 14);
        LocalDate l3 = LocalDate.of(2027, 1, 19);
        jdbc.sql("""
                INSERT INTO performance_cycle (
                    cycle_id, status, goal_setting_end, self_review_end, l1_review_end, l2_review_end, l3_review_end
                ) VALUES (5, 'LAUNCHED', ?, ?, ?, ?, ?)
                """).params(goal, self, l1, l2, l3).update();

        Db db = new Db(jdbc) {
            @Override
            public int update(String sql, Object... args) {
                if (sql.contains("UPDATE evaluation e JOIN")) {
                    throw new DataAccessResourceFailureException("Simulated deadline synchronization failure");
                }
                return super.update(sql, args);
            }
        };
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.userId()).thenReturn(9L);
        CycleOperationsService target = new CycleOperationsService(
                db,
                mock(EmployeeCycles.class),
                new ReleaseReadiness(db),
                currentUser,
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );
        CycleOperationsService service = transactionalProxy(target, dataSource);

        assertThatThrownBy(() -> service.extend(5L, null, Map.of(
                Stage.SELF, LocalDate.of(2027, 1, 10)
        ))).isInstanceOf(DataAccessResourceFailureException.class);

        var persistedCycle = db.find("SELECT * FROM performance_cycle WHERE cycle_id = ?", 5L).orElseThrow();
        assertThat(persistedCycle.date("goal_setting_end")).isEqualTo(goal);
        assertThat(persistedCycle.date("self_review_end")).isEqualTo(self);
        assertThat(persistedCycle.date("l1_review_end")).isEqualTo(l1);
        assertThat(persistedCycle.date("l2_review_end")).isEqualTo(l2);
        assertThat(persistedCycle.date("l3_review_end")).isEqualTo(l3);
    }

    private CycleOperationsService transactionalProxy(CycleOperationsService target, DataSource dataSource) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new TransactionInterceptor(
                new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()
        ));
        return (CycleOperationsService) proxyFactory.getProxy();
    }
}
