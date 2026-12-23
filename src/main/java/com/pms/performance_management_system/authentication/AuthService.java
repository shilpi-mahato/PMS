
package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.configuration.AppProperties;

import java.time.Instant;
import java.util.List;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    public static final String AUTHORITIES_CLAIM = "authorities";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder encoder;
    private final LoginAttemptService attempts;
    private final AppProperties props;

    public LoginResponse login(LoginRequest request) {

        String username = request.username();

        // Check whether this username is currently allowed to attempt login.
        attempts.checkAllowed(username);

        Authentication auth;

        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            username,
                            request.password()
                    )
            );

        } catch (AuthenticationException ex) {

            // Record unsuccessful login attempt.
            attempts.recordFailure(username);

            // Prevent newline characters from corrupting log entries.
            log.warn(
                    "Failed login for {}",
                    username.replaceAll("[\\r\\n]", "_")
            );

            throw ex;
        }

        // Clear previous failed attempts after successful authentication.
        attempts.reset(username);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(auth.getName())
                .claim(AUTHORITIES_CLAIM, names(auth))
                .issuedAt(now)
                .expiresAt(now.plus(props.tokenLifetime()))
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        log.info("User {} logged in", auth.getName());

        String token = encoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();

        return new LoginResponse(token);
    }

    public CurrentUserResponse currentUser(Authentication auth) {

        return new CurrentUserResponse(
                auth.getName(),
                names(auth)
        );
    }

    private List<String> names(Authentication auth) {

        return auth.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(name -> !name.startsWith("FACTOR_"))
                .sorted()
                .toList();
    }
}
