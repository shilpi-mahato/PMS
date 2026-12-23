package com.pms.performance_management_system.common.configuration;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String jwtSecret, Duration tokenLifetime, String corsOrigin) {
}