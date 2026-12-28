
package com.pms.performance_management_system.common.exception_handling;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        Map<String, String> fieldErrors
) {

    public ApiError {
        Objects.requireNonNull(timestamp, "Timestamp must not be null");
        Objects.requireNonNull(code, "Error code must not be null");
        Objects.requireNonNull(message, "Error message must not be null");

        fieldErrors = fieldErrors == null
                ? Map.of()
                : Map.copyOf(fieldErrors);
    }
}
