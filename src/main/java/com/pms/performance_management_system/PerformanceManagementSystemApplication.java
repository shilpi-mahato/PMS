package com.pms.performance_management_system;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PerformanceManagementSystemApplication {

	public static void main(String[] args) {
		SpringApplication.run(PerformanceManagementSystemApplication.class, args);
	}
}