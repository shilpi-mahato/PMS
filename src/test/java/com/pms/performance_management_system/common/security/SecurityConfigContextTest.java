
package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.common.configuration.AppProperties;
import com.pms.performance_management_system.common.configuration.SecurityConfig;

import java.time.Duration;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigContextTest {

    private static final String JWT_SECRET =
            "abcdefghijklmnopqrstuvwxyz123456";

    private static final String FRONTEND_ORIGIN =
            "http://localhost:5173";

    private final WebApplicationContextRunner contextRunner =
            new WebApplicationContextRunner()
                    .withUserConfiguration(
                            TestWebSecurityConfiguration.class,
                            SecurityConfig.class
                    )
                    .withBean(
                            AppProperties.class,
                            () -> new AppProperties(
                                    JWT_SECRET,
                                    Duration.ofHours(1),
                                    FRONTEND_ORIGIN
                            )
                    )
                    .withBean(
                            SecurityErrorHandler.class,
                            () -> org.mockito.Mockito.mock(
                                    SecurityErrorHandler.class
                            )
                    )
                    .withBean(
                            JwtTokenService.class,
                            () -> org.mockito.Mockito.mock(JwtTokenService.class)
                    );

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class TestWebSecurityConfiguration {
    }

    @Test
    void shouldCreateSecurityBeansWithoutDatabase() {

        contextRunner.run(context -> {

            assertThat(context).hasNotFailed();

            assertThat(context).hasSingleBean(SecurityFilterChain.class);
            assertThat(context).hasSingleBean(CorsConfigurationSource.class);
            assertThat(context).hasSingleBean(SecretKey.class);
            assertThat(context).hasSingleBean(JwtEncoder.class);
            assertThat(context).hasSingleBean(JwtDecoder.class);
            assertThat(context).hasSingleBean(AuthenticationManager.class);
            assertThat(context).hasSingleBean(PasswordEncoder.class);

        });
    }

    @Test
    void shouldConfigureCorsWithOnlyConfiguredFrontendOrigin() {

        contextRunner.run(context -> {

            assertThat(context).hasNotFailed();

            CorsConfigurationSource source =
                    context.getBean(CorsConfigurationSource.class);

            CorsConfiguration cors = source.getCorsConfiguration(
                    new org.springframework.mock.web.MockHttpServletRequest(
                            "GET",
                            "/api/v1/test"
                    )
            );

            assertThat(cors).isNotNull();

            assertThat(cors.getAllowedOrigins())
                    .containsExactly(FRONTEND_ORIGIN);

            assertThat(cors.getAllowedMethods())
                    .containsExactly(
                            "GET",
                            "POST",
                            "PUT",
                            "PATCH",
                            "DELETE",
                            "OPTIONS"
                    );

            assertThat(cors.getAllowedHeaders())
                    .containsExactly("Authorization", "Content-Type");

            assertThat(cors.getExposedHeaders())
                    .containsExactly("Authorization");

            assertThat(cors.getMaxAge()).isEqualTo(1800L);

            assertThat(cors.getAllowCredentials()).isFalse();

        });
    }
}
