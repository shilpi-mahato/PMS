package com.pms.performance_management_system.common.audit;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SystemAuditorContext {

    private static final String SYSTEM_USERNAME = "SYSTEM_JOB";
    private static final String SYSTEM_AUTHORITY = "ROLE_SYSTEM_JOB";

    public <T> T execute(Supplier<T> operation) {
        Objects.requireNonNull(operation, "Operation must not be null");

        SecurityContext previousContext =
                SecurityContextHolder.getContext();

        SecurityContext systemContext =
                SecurityContextHolder.createEmptyContext();

        systemContext.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        SYSTEM_USERNAME,
                        null,
                        List.of(new SimpleGrantedAuthority(SYSTEM_AUTHORITY))
                )
        );

        SecurityContextHolder.setContext(systemContext);

        try {
            return operation.get();
        } finally {
            SecurityContextHolder.setContext(previousContext);
        }
    }

    public void execute(Runnable operation) {
        Objects.requireNonNull(operation, "Operation must not be null");

        execute(() -> {
            operation.run();
            return null;
        });
    }
}