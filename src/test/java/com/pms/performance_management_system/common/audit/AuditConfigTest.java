
package com.pms.performance_management_system.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

class AuditConfigTest {

    private JdbcClient jdbc;

    private JdbcClient.StatementSpec statement;

    private JdbcClient.MappedQuerySpec<Long> query;

    private AuditConfig auditConfig;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        jdbc = mock(JdbcClient.class);
        statement = mock(JdbcClient.StatementSpec.class);
        query = mock(JdbcClient.MappedQuerySpec.class);

        auditConfig = new AuditConfig();

        when(jdbc.sql(anyString())).thenReturn(statement);

        when(statement.param("alice")).thenReturn(statement);
        when(statement.param("SYSTEM_JOB")).thenReturn(statement);

        when(statement.query(Long.class)).thenReturn(query);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldResolveAuthenticatedUserId() {

        setAuthenticatedUser("alice");

        when(query.optional()).thenReturn(Optional.of(42L));

        Optional<Long> result =
                auditConfig.auditorAware(jdbc).getCurrentAuditor();

        assertThat(result).contains(42L);

        verify(statement).param("alice");
    }

    @Test
    void shouldResolveSystemUserIdDuringSystemExecution() {

        when(query.optional()).thenReturn(Optional.of(99L));

        Optional<Long> result = new SystemAuditorContext().execute(
                () -> auditConfig.auditorAware(jdbc).getCurrentAuditor()
        );

        assertThat(result).contains(99L);

        verify(statement).param("SYSTEM_JOB");
    }

    @Test
    void shouldReturnEmptyWhenAuthenticationIsMissing() {

        SecurityContextHolder.clearContext();

        Optional<Long> result =
                auditConfig.auditorAware(jdbc).getCurrentAuditor();

        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnEmptyForAnonymousAuthentication() {

        var anonymous = new AnonymousAuthenticationToken(
                "test-key",
                "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
        );

        SecurityContextHolder.getContext().setAuthentication(anonymous);

        Optional<Long> result =
                auditConfig.auditorAware(jdbc).getCurrentAuditor();

        assertThat(result).isEmpty();
    }

    private void setAuthenticatedUser(String username) {

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        username,
                        null,
                        AuthorityUtils.createAuthorityList("ROLE_EMPLOYEE")
                )
        );
    }
}
