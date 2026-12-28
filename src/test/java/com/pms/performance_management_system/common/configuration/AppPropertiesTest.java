
package com.pms.performance_management_system.common.configuration;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppPropertiesTest {

    private static final String VALID_SECRET =
            "TestSecret_2026_ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final String VALID_CORS_ORIGIN =
            "http://localhost:5173";

    @Test
    void shouldCreatePropertiesWithValidConfiguration() {

        AppProperties properties = new AppProperties(
                VALID_SECRET,
                Duration.ofHours(1),
                VALID_CORS_ORIGIN
        );

        assertEquals(VALID_SECRET, properties.jwtSecret());
        assertEquals(Duration.ofHours(1), properties.tokenLifetime());
        assertEquals(VALID_CORS_ORIGIN, properties.corsOrigin());
    }

    @Test
    void shouldRejectZeroTokenLifetime() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AppProperties(
                        VALID_SECRET,
                        Duration.ZERO,
                        VALID_CORS_ORIGIN
                )
        );
    }

    @Test
    void shouldRejectNegativeTokenLifetime() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AppProperties(
                        VALID_SECRET,
                        Duration.ofMinutes(-5),
                        VALID_CORS_ORIGIN
                )
        );
    }

    @Test
    void shouldAcceptPositiveTokenLifetime() {

        assertDoesNotThrow(
                () -> new AppProperties(
                        VALID_SECRET,
                        Duration.ofMinutes(15),
                        VALID_CORS_ORIGIN
                )
        );
    }
}
