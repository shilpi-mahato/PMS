
package com.pms.performance_management_system.authentication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.pms.performance_management_system.common.configuration.AppProperties;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.JwtTokenService;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.user_management.repository.AppUserRepository;
import com.pms.performance_management_system.user_management.entity.AppUser;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtEncoder encoder;

    @Mock
    private LoginAttemptService attempts;

    @Mock
    private JwtTokenService jwtTokens;

    @Mock
    private AppUserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditLog audit;

    @Mock
    private CurrentUser currentUser;

    private AuthService authService;

    private Logger logger;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {

        authService = new AuthService(
                authenticationManager,
                encoder,
                attempts,
                new AppProperties(
                        "unused",
                        Duration.ofHours(1),
                        "unused"
                ),
                jwtTokens,
                users,
                passwordEncoder,
                audit,
                currentUser
        );

        logger = (Logger) LoggerFactory.getLogger(AuthService.class);

        logAppender = new ListAppender<>();
        logAppender.start();

        logger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {

        if (logger != null && logAppender != null) {
            logger.detachAppender(logAppender);
            logAppender.stop();
        }
    }

    @Test
    void loginPutsAuthoritiesInToken() {

        when(authenticationManager.authenticate(any()))
                .thenReturn(
                        new TestingAuthenticationToken(
                                "hr",
                                "x",
                                "HR_ADMIN"
                        )
                );
        when(users.mustChangePasswordByUsername("hr")).thenReturn(false);

        when(encoder.encode(any())).thenReturn(
                Jwt.withTokenValue("token")
                        .header("alg", "HS256")
                        .subject("hr")
                        .build()
        );

        LoginResponse response =
                authService.login(new LoginRequest("hr", "x"));

        ArgumentCaptor<JwtEncoderParameters> params =
                ArgumentCaptor.forClass(JwtEncoderParameters.class);

        verify(encoder).encode(params.capture());

        assertThat(response.token()).isEqualTo("token");

        assertThat(
                params.getValue()
                        .getClaims()
                        .getClaimAsStringList(AuthService.AUTHORITIES_CLAIM)
        ).containsExactly("HR_ADMIN");
        assertThat(Boolean.TRUE.equals(
                params.getValue().getClaims().getClaim("password_change_required")
        )).isFalse();

        verify(attempts).checkAllowed("hr");
        verify(attempts).reset("hr");
    }

    @Test
    void loginRequiresPasswordChangeWhenAccountIsMarkedForFirstLoginChange() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(new TestingAuthenticationToken("hr", "temporary", "HR_ADMIN"));
        when(users.mustChangePasswordByUsername("hr")).thenReturn(true);
        when(encoder.encode(any())).thenReturn(
                Jwt.withTokenValue("token").header("alg", "HS256").subject("hr").build());

        authService.login(new LoginRequest("hr", "temporary"));

        ArgumentCaptor<JwtEncoderParameters> params = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(params.capture());
        assertThat(Boolean.TRUE.equals(
                params.getValue().getClaims().getClaim("password_change_required")
        )).isTrue();
    }

    @Test
    void wrongPasswordCreatesNoToken() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(
                () -> authService.login(
                        new LoginRequest("hr", "wrong")
                )
        ).isInstanceOf(BadCredentialsException.class);

        verify(attempts).checkAllowed("hr");
        verify(attempts).recordFailure("hr");

        verifyNoInteractions(encoder);
    }

    @Test
    void failedLoginShouldLogWarningWithoutExposingCredentials() {

        String username = "private.employee";
        String password = "SecretPassword123";

        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(
                () -> authService.login(
                        new LoginRequest(username, password)
                )
        ).isInstanceOf(BadCredentialsException.class);

        assertThat(logAppender.list)
                .anySatisfy(event -> {

                    assertThat(event.getLevel()).isEqualTo(Level.WARN);

                    assertThat(event.getFormattedMessage())
                            .isEqualTo("Authentication failed");

                    assertThat(event.getFormattedMessage())
                            .doesNotContain(username, password);
                });
    }

    @Test
    void successfulLoginShouldLogInfoWithoutExposingToken() {

        String username = "private.employee";
        String password = "SecretPassword123";
        String token = "sensitive-jwt-token";

        when(authenticationManager.authenticate(any()))
                .thenReturn(
                        new TestingAuthenticationToken(
                                username,
                                password,
                                "HR_ADMIN"
                        )
                );
        when(users.mustChangePasswordByUsername(username)).thenReturn(false);

        when(encoder.encode(any()))
                .thenReturn(
                        Jwt.withTokenValue(token)
                                .header("alg", "HS256")
                                .subject(username)
                                .build()
                );

        LoginResponse response =
                authService.login(
                        new LoginRequest(username, password)
                );

        assertThat(response.token()).isEqualTo(token);

        assertThat(logAppender.list)
                .anySatisfy(event -> {

                    assertThat(event.getLevel()).isEqualTo(Level.INFO);

                    assertThat(event.getFormattedMessage())
                            .isEqualTo("Authentication successful");

                    assertThat(event.getFormattedMessage())
                            .doesNotContain(username, password, token);
                });
    }

    @Test
    void passwordChangeUpdatesTheHashAndRevokesTheCurrentToken() {
        AppUser user = AppUser.createSystemAccount("hr");
        ReflectionTestUtils.setField(user, "id", 12L);
        Jwt token = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .claim("jti", UUID.randomUUID().toString())
                .issuedAt(Instant.now().minusSeconds(1))
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(
                token,
                List.of(new SimpleGrantedAuthority(JwtTokenService.PASSWORD_CHANGE_ONLY))
        );
        when(users.findByUsername("hr")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("temporary", user.getPasswordHash())).thenReturn(true);
        when(passwordEncoder.matches("NewSecurePassword123", user.getPasswordHash())).thenReturn(false);
        when(passwordEncoder.encode("NewSecurePassword123")).thenReturn("new-hash");

        authService.changePassword(authentication, "temporary", "NewSecurePassword123");

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(users).save(user);
        verify(jwtTokens).revoke(token);
        verify(audit).record("USER", user.getId(), "PASSWORD_CHANGE", user.getId(), null);
    }
}
