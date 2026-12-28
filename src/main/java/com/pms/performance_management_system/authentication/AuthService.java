
package com.pms.performance_management_system.authentication;

import com.pms.performance_management_system.common.configuration.AppProperties;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.security.JwtTokenService;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.user_management.entity.AppUser;
import com.pms.performance_management_system.user_management.repository.AppUserRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    public static final String AUTHORITIES_CLAIM = "authorities";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder encoder;
    private final LoginAttemptService attempts;
    private final AppProperties props;
    private final JwtTokenService jwtTokens;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditLog audit;
    private final CurrentUser currentUser;

    @Transactional(
            isolation = Isolation.READ_COMMITTED,
            noRollbackFor = AuthenticationException.class
    )
    public LoginResponse login(LoginRequest request) {
        return attemptLogin(request);
    }

    private LoginResponse attemptLogin(LoginRequest request) {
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

            // Do not expose usernames or credentials in authentication logs.
            log.warn("Authentication failed");

            throw ex;
        }

        // Clear previous failed attempts after successful authentication.
        attempts.reset(username);

        Instant now = Instant.now();
        boolean mustChangePassword = Boolean.TRUE.equals(users.mustChangePasswordByUsername(auth.getName()));

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(auth.getName())
                .id(UUID.randomUUID().toString())
                .claim(AUTHORITIES_CLAIM, names(auth))
                .claim("password_change_required", mustChangePassword)
                .issuedAt(now)
                .expiresAt(now.plus(props.tokenLifetime()))
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        String token = encoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();

        // Log success only after the token has been generated.
        log.info("Authentication successful");

        return new LoginResponse(token);
    }

    public void logout(Authentication auth) {
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            throw new IllegalArgumentException("A bearer token is required to log out");
        }
        jwtTokens.revoke(jwtAuth.getToken());
    }

    public CurrentUserResponse currentUser(Authentication auth) {
        boolean mustChangePassword = auth instanceof JwtAuthenticationToken jwtAuth
                && Boolean.TRUE.equals(jwtAuth.getToken().getClaim("password_change_required"));
        return new CurrentUserResponse(
                auth.getName(),
                names(auth),
                mustChangePassword,
                currentUser.isDirector()
        );
    }

    @Transactional
    public void changePassword(Authentication auth, String currentPassword, String newPassword) {
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            throw new BusinessRuleException("A bearer token is required to change the password");
        }
        if (newPassword == null || newPassword.length() < 12) {
            throw new BusinessRuleException("The new password must contain at least 12 characters");
        }
        AppUser user = users.findByUsername(jwtAuth.getName())
                .orElseThrow(() -> new BusinessRuleException("The account is no longer available"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("The current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("The new password must be different from the current password");
        }
        user.changePassword(passwordEncoder.encode(newPassword));
        users.save(user);
        audit.record("USER", user.getId(), "PASSWORD_CHANGE", user.getId(), null);
        jwtTokens.revoke(jwtAuth.getToken());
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
