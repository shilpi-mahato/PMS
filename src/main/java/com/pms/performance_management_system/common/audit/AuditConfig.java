package com.pms.performance_management_system.common.audit;

import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Configuration
@EnableJpaAuditing
public class AuditConfig {

    private static final String SYSTEM_USERNAME = "SYSTEM_JOB";

    @Bean
    public AuditorAware<Long> auditorAware(JdbcClient jdbc) {
        return () -> {
            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();

            if (authentication == null
                    || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken) {
                return Optional.empty();
            }

            String username = authentication.getName();

            if (SYSTEM_USERNAME.equals(username)) {
                return findUserId(jdbc, SYSTEM_USERNAME);
            }

            return findUserId(jdbc, username);
        };
    }

    private Optional<Long> findUserId(JdbcClient jdbc, String username) {
        return jdbc.sql("""
                        SELECT user_id
                        FROM app_user
                        WHERE username = ?
                        """)
                .param(username)
                .query(Long.class)
                .optional();
    }
}