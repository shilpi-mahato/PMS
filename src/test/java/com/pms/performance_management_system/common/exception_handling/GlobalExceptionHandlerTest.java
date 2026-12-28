
package com.pms.performance_management_system.common.exception_handling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private static final Instant FIXED_INSTANT =
            Instant.parse("2026-12-23T09:00:00Z");

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler(clock))
                .build();
    }

    @Test
    void shouldReturnNotFoundResponse() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Employee not found"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.timestamp").value(
                        FIXED_INSTANT.toString()
                ));
    }


    @Test
    void shouldReturnBusinessRuleViolation() throws Exception {
        mockMvc.perform(get("/test/business-rule"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE_CONTENT"))
                .andExpect(jsonPath("$.message").value(
                        "Employee is not eligible for this operation"
                ));
    }


    @Test
    void shouldReturnConflictResponse() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "Employee record already exists"
                ));
    }

    @Test
    void shouldReturnTooManyRequests() throws Exception {
        mockMvc.perform(get("/test/rate-limit"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(jsonPath("$.message").value(
                        "Too many failed login attempts. Try again later."
                ));
    }

    @Test
    void shouldReturnGenericResponseForUnexpectedException()
            throws Exception {

        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value(
                        "INTERNAL_SERVER_ERROR"
                ))
                .andExpect(jsonPath("$.message").value(
                        "An unexpected error occurred"
                ))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString(
                                        "Sensitive database detail"
                                )
                        )));
    }

    @Test
    void shouldReturnValidationErrorsForInvalidRequest()
            throws Exception {

        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "",
                                    "email": "invalid-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void shouldReturnBadRequestForMalformedJson()
            throws Exception {

        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }


    @Test
    void shouldKeepValidationErrorsIsolatedBetweenConcurrentRequests()
            throws Exception {

        var executor = java.util.concurrent.Executors
                .newFixedThreadPool(2);

        var ready = new java.util.concurrent.CountDownLatch(2);
        var start = new java.util.concurrent.CountDownLatch(1);

        try {
            var firstRequest = executor.submit(() -> {
                ready.countDown();

                if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent test timed out");
                }

                return mockMvc.perform(post("/test/validate")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                        "name": "",
                                        "email": "valid@example.com"
                                    }
                                    """))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
            });

            var secondRequest = executor.submit(() -> {
                ready.countDown();

                if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent test timed out");
                }

                return mockMvc.perform(post("/test/validate")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                        "name": "Alice",
                                        "email": "invalid-email"
                                    }
                                    """))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
            });

            assertThat(ready.await(
                    5, java.util.concurrent.TimeUnit.SECONDS
            )).isTrue();

            start.countDown();

            String firstResponse = firstRequest.get(
                    10, java.util.concurrent.TimeUnit.SECONDS
            );

            String secondResponse = secondRequest.get(
                    10, java.util.concurrent.TimeUnit.SECONDS
            );

            assertThat(firstResponse)
                    .contains("\"name\"")
                    .doesNotContain("\"email\"");

            assertThat(secondResponse)
                    .contains("\"email\"")
                    .doesNotContain("\"name\"");

        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldLogUnexpectedErrorWithoutSensitiveExceptionDetails()
            throws Exception {

        Logger logger = (Logger) LoggerFactory.getLogger(
                GlobalExceptionHandler.class
        );

        ListAppender<ILoggingEvent> appender =
                new ListAppender<>();

        appender.start();
        logger.addAppender(appender);

        try {
            mockMvc.perform(get("/test/unexpected"))
                    .andExpect(status().isInternalServerError());

            assertThat(appender.list).hasSize(1);

            ILoggingEvent event = appender.list.get(0);

            assertThat(event.getFormattedMessage())
                    .contains("GET")
                    .contains("/test/unexpected")
                    .contains("IllegalStateException")
                    .doesNotContain("Sensitive database detail");

            assertThat(event.getThrowableProxy()).isNull();

        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }


    @RestController
    static class TestController {

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Employee not found");
        }

        @GetMapping("/test/business-rule")
        void businessRule() {
            throw new BusinessRuleException(
                    "Employee is not eligible for this operation"
            );
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException(
                    "Employee record already exists"
            );
        }

        @GetMapping("/test/rate-limit")
        void rateLimit() {
            throw new TooManyAttemptsException();
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException(
                    "Sensitive database detail: internal SQL information"
            );
        }
        @GetMapping("/test/integrity")
        void integrity() {
            throw new DataIntegrityViolationException(
                    "Sensitive SQL details: INSERT INTO employee ..."
            );
        }

        @GetMapping("/test/stale")
        void stale() {
            throw new OptimisticLockingFailureException(
                    "Internal version mismatch details"
            );
        }

        @PostMapping("/test/validate")
        void validate(@RequestBody @jakarta.validation.Valid TestRequest request) {
            // Validation occurs before this method executes.
        }
    }

    record TestRequest(
            @jakarta.validation.constraints.NotBlank
            String name,

            @jakarta.validation.constraints.Email
            @jakarta.validation.constraints.NotBlank
            String email
    ) {
    }

    @Test
    void shouldReturnConflictForDatabaseIntegrityViolation()
            throws Exception {

        mockMvc.perform(get("/test/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "The record conflicts with existing data."
                ))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("SQL")
                        )
                ));
    }

    @Test
    void shouldReturnConflictForOptimisticLockingFailure()
            throws Exception {

        mockMvc.perform(get("/test/stale"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "This record was changed by someone else. Reload and try again."
                ));
    }

}
