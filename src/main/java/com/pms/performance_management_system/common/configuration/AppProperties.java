
package com.pms.performance_management_system.common.configuration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Centralized configuration for application-specific properties.
 *
 * Values are loaded from properties with the "app" prefix
 * and validated during application startup.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(

        @NotBlank(message = "JWT secret must not be blank")
        @Size(
                min = 32,
                message = "JWT secret must contain at least 32 characters"
        )
        String jwtSecret,

        @NotNull(message = "Token lifetime must be configured")
        Duration tokenLifetime,

        @NotBlank(message = "CORS origin must not be blank")
        String corsOrigin

) {

    /**
     * Performs additional validation that standard Bean Validation
     * constraints cannot express directly for Duration.
     */
    public AppProperties {
        if (tokenLifetime != null
                && (tokenLifetime.isZero() || tokenLifetime.isNegative())) {
            throw new IllegalArgumentException(
                    "Token lifetime must be greater than zero"
            );
        }
    }
}
