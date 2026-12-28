
package com.pms.performance_management_system.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

class SystemAuditorContextTest {

    private final SystemAuditorContext systemContext =
            new SystemAuditorContext();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRestoreOriginalUserAfterSystemExecution() {
        setAuthentication("alice");

        String result = systemContext.execute(() -> {
            assertThat(currentUsername()).isEqualTo("SYSTEM_JOB");
            return "completed";
        });

        assertThat(result).isEqualTo("completed");
        assertThat(currentUsername()).isEqualTo("alice");
    }

    @Test
    void shouldRestoreOriginalUserWhenOperationThrowsException() {
        setAuthentication("alice");

        assertThatThrownBy(() ->
                systemContext.execute(() -> {
                    assertThat(currentUsername()).isEqualTo("SYSTEM_JOB");
                    throw new IllegalStateException("Job failed");
                })
        ).isInstanceOf(IllegalStateException.class)
                .hasMessage("Job failed");

        assertThat(currentUsername()).isEqualTo("alice");
    }

    @Test
    void shouldUseSystemAuthorityOnlyDuringSystemExecution() {
        setAuthentication("alice");

        systemContext.execute(() -> {
            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();

            assertThat(authentication.getName()).isEqualTo("SYSTEM_JOB");
            assertThat(authentication.getAuthorities())
                    .extracting("authority")
                    .containsExactly("ROLE_SYSTEM_JOB");
            assertThat(authentication.isAuthenticated()).isTrue();
        });

        assertThat(currentUsername()).isEqualTo("alice");
    }

    @Test
    void shouldIsolateConcurrentSystemExecutions() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch bothInsideSystemContext = new CountDownLatch(2);
        CountDownLatch allowCompletion = new CountDownLatch(1);

        try {
            Future<String> first = executor.submit(() -> {
                setAuthentication("alice");

                systemContext.execute(() -> {
                    assertThat(currentUsername()).isEqualTo("SYSTEM_JOB");
                    bothInsideSystemContext.countDown();
                    await(allowCompletion);
                });

                return currentUsername();
            });

            Future<String> second = executor.submit(() -> {
                setAuthentication("bob");

                systemContext.execute(() -> {
                    assertThat(currentUsername()).isEqualTo("SYSTEM_JOB");
                    bothInsideSystemContext.countDown();
                    await(allowCompletion);
                });

                return currentUsername();
            });

            assertThat(bothInsideSystemContext.await(5, TimeUnit.SECONDS))
                    .isTrue();

            allowCompletion.countDown();

            assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo("alice");
            assertThat(second.get(5, TimeUnit.SECONDS)).isEqualTo("bob");

        } finally {
            allowCompletion.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS))
                    .isTrue();
        }
    }

    private void setAuthentication(String username) {
        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        username,
                        null,
                        List.of()
                )
        );

        SecurityContextHolder.setContext(context);
    }

    private String currentUsername() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        return authentication == null ? null : authentication.getName();
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for concurrent execution"
                );
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Concurrent test interrupted", exception
            );
        }
    }
}
