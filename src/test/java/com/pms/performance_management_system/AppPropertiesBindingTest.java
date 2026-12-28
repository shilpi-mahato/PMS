
package com.pms.performance_management_system;

import com.pms.performance_management_system.common.configuration.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class AppPropertiesBindingTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner()
                    .withUserConfiguration(TestConfiguration.class);

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AppProperties.class)
    static class TestConfiguration {
    }

    @Test
    void shouldBindValidApplicationProperties() {
        contextRunner
                .withPropertyValues(
                        "app.jwt-secret=abcdefghijklmnopqrstuvwxyz123456",
                        "app.token-lifetime=1h",
                        "app.cors-origin=http://localhost:5173"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();

                    AppProperties properties =
                            context.getBean(AppProperties.class);

                    assertThat(properties.jwtSecret())
                            .isEqualTo("abcdefghijklmnopqrstuvwxyz123456");

                    assertThat(properties.tokenLifetime())
                            .hasSeconds(3600);

                    assertThat(properties.corsOrigin())
                            .isEqualTo("http://localhost:5173");
                });
    }

    @Test
    void shouldRejectBlankJwtSecret() {
        contextRunner
                .withPropertyValues(
                        "app.jwt-secret=",
                        "app.token-lifetime=1h",
                        "app.cors-origin=http://localhost:5173"
                )
                .run(context ->
                        assertThat(context).hasFailed()
                );
    }

    @Test
    void shouldRejectShortJwtSecret() {
        contextRunner
                .withPropertyValues(
                        "app.jwt-secret=short-secret",
                        "app.token-lifetime=1h",
                        "app.cors-origin=http://localhost:5173"
                )
                .run(context ->
                        assertThat(context).hasFailed()
                );
    }

    @Test
    void shouldRejectBlankCorsOrigin() {
        contextRunner
                .withPropertyValues(
                        "app.jwt-secret=abcdefghijklmnopqrstuvwxyz123456",
                        "app.token-lifetime=1h",
                        "app.cors-origin="
                )
                .run(context ->
                        assertThat(context).hasFailed()
                );
    }

    @Test
    void shouldRejectZeroTokenLifetime() {
        contextRunner
                .withPropertyValues(
                        "app.jwt-secret=abcdefghijklmnopqrstuvwxyz123456",
                        "app.token-lifetime=0s",
                        "app.cors-origin=http://localhost:5173"
                )
                .run(context ->
                        assertThat(context).hasFailed()
                );
    }
}
