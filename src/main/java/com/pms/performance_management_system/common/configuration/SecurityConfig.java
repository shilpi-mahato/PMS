
package com.pms.performance_management_system.common.configuration;

import com.pms.performance_management_system.common.security.JwtTokenService;
import com.pms.performance_management_system.common.security.SecurityErrorHandler;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authorization.AuthorizationDecision;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            SecurityErrorHandler errors,
            JwtTokenService jwtTokens
    ) throws Exception {

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s ->
                        s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(
                                "/api/v1/auth/login",
                                "/error",
                                "/actuator/health"
                        ).permitAll()
                        .requestMatchers(
                                "/api/v1/auth/me",
                                "/api/v1/auth/logout",
                                "/api/v1/auth/change-password"
                        ).authenticated()
                        .anyRequest().access((authentication, context) -> {
                            var auth = authentication.get();
                            boolean passwordChangeOnly = auth.getAuthorities().stream()
                                    .anyMatch(authority -> JwtTokenService.PASSWORD_CHANGE_ONLY
                                            .equals(authority.getAuthority()));
                            return new AuthorizationDecision(
                                    auth.isAuthenticated()
                                            && !(auth instanceof AnonymousAuthenticationToken)
                                            && !passwordChangeOnly
                            );
                        })
                )
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors)
                        .jwt(j -> j.jwtAuthenticationConverter(jwtTokens::authenticate)))
                .build();
    }


    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {

        CorsConfiguration cors = new CorsConfiguration();

        // Only the configured frontend origin is trusted.
        cors.setAllowedOrigins(List.of(props.corsOrigin()));

        // Explicitly permitted HTTP methods.
        cors.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        // Explicitly permitted request headers.
        cors.setAllowedHeaders(
                List.of("Authorization", "Content-Type")
        );

        // Headers the frontend is allowed to read.
        cors.setExposedHeaders(
                List.of("Authorization")
        );

        // Cache valid preflight responses for 30 minutes.
        cors.setMaxAge(1800L);

        // Credentials are intentionally disabled because authentication
        // uses bearer tokens rather than cross-origin cookies.
        cors.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", cors);

        return source;
    }


    @Bean
    public SecretKey jwtKey(AppProperties props) {

        return new SecretKeySpec(
                props.jwtSecret().getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey key) {

        return NimbusJwtDecoder
                .withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config
    ) throws Exception {

        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
