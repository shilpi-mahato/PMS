package com.pms.performance_management_system.common.configuration;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfiguration {

    @Bean
    Clock testClock() {
        return Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"));
    }
}
