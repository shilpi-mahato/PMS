package com.pms.performance_management_system.common.audit;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;

@Configuration
@EnableJpaAuditing
public class AuditConfig {

    /** The logged-in user's id, or SYSTEM_JOB when nobody is logged in. */
    @Bean
    public AuditorAware<Long> auditorAware(JdbcClient jdbc) {
        return () -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            String username = auth == null ? "SYSTEM_JOB" : auth.getName();
            // plain JDBC: a JPA query here could trigger another flush
            Optional<Long> id = jdbc.sql("SELECT user_id FROM app_user WHERE username = ?")
                    .param(username).query(Long.class).optional();
            return id;
        };
    }
}