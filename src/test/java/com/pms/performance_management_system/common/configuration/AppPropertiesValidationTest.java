
package com.pms.performance_management_system.common.configuration;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AppPropertiesValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private static final String VALID_SECRET =
            "TestSecret_2026_ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void shouldAcceptValidProperties() {

        AppProperties properties = new AppProperties(
                VALID_SECRET,
                Duration.ofHours(1),
                "http://localhost:5173"
        );

        assertTrue(validator.validate(properties).isEmpty());
    }

    @Test
    void shouldRejectBlankJwtSecret() {

        AppProperties properties = new AppProperties(
                " ",
                Duration.ofHours(1),
                "http://localhost:5173"
        );

        Set<String> violations = getViolationProperties(properties);

        assertTrue(violations.contains("jwtSecret"));
    }

    @Test
    void shouldRejectShortJwtSecret() {

        AppProperties properties = new AppProperties(
                "short-secret",
                Duration.ofHours(1),
                "http://localhost:5173"
        );

        Set<String> violations = getViolationProperties(properties);

        assertTrue(violations.contains("jwtSecret"));
    }

    @Test
    void shouldRejectBlankCorsOrigin() {

        AppProperties properties = new AppProperties(
                VALID_SECRET,
                Duration.ofHours(1),
                " "
        );

        Set<String> violations = getViolationProperties(properties);

        assertTrue(violations.contains("corsOrigin"));
    }

    @Test
    void shouldRejectNullTokenLifetime() {

        AppProperties properties = new AppProperties(
                VALID_SECRET,
                null,
                "http://localhost:5173"
        );

        Set<String> violations = getViolationProperties(properties);

        assertTrue(violations.contains("tokenLifetime"));
    }

    private Set<String> getViolationProperties(AppProperties properties) {

        return validator.validate(properties)
                .stream()
                .map(violation ->
                        violation.getPropertyPath().toString()
                )
                .collect(Collectors.toSet());
    }
}
