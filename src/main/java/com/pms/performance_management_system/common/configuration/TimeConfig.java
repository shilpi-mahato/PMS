package com.pms.performance_management_system.common.configuration;



import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

    /** Deadlines and "today" are decided in the company time zone, whatever zone the server uses. */
    private static final ZoneId COMPANY_ZONE = ZoneId.of("Asia/Kolkata");

    @Bean
    public Clock clock() {
        return Clock.system(COMPANY_ZONE);
    }
}