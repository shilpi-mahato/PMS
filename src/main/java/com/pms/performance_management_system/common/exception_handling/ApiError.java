package com.pms.performance_management_system.common.exception_handling;

import java.time.Instant;
import java.util.Map;

public record ApiError(Instant timestamp, int status, String code,
                       String message, Map<String, String> fieldErrors) {
}