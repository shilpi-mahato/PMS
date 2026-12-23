
package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.configuration.AppProperties;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    AuthenticationManager authenticationManager;

    @Mock
    JwtEncoder encoder;

    @Mock
    LoginAttemptService attempts;

    AuthService authService;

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
                )
        );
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

        verify(attempts).checkAllowed("hr");
        verify(attempts).reset("hr");
    }

    @Test
    void wrongPasswordCreatesNoToken() {

        when(authenticationManager.authenticate(any()))
                .thenThrow(
                        new BadCredentialsException("bad")
                );

        assertThatThrownBy(
                () -> authService.login(
                        new LoginRequest("hr", "wrong")
                )
        ).isInstanceOf(BadCredentialsException.class);

        verify(attempts).checkAllowed("hr");
        verify(attempts).recordFailure("hr");

        verifyNoInteractions(encoder);
    }
}
