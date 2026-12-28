package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.authentication.AuthService;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class JwtTokenService {

    public static final String PASSWORD_CHANGE_ONLY = "PASSWORD_CHANGE_ONLY";

    private final JdbcClient jdbc;

    public JwtTokenService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void revoke(Jwt token) {
        String tokenId = token.getId();
        Instant expiresAt = token.getExpiresAt();
        if (tokenId == null || expiresAt == null) {
            throw new InvalidBearerTokenException("Token cannot be revoked");
        }

        jdbc.sql("DELETE FROM revoked_token WHERE expires_at_epoch <= ?")
                .param(Instant.now().getEpochSecond())
                .update();
        jdbc.sql("""
                INSERT INTO revoked_token (token_id, expires_at_epoch)
                VALUES (?, ?)
                """)
                .param(tokenId)
                .param(expiresAt.getEpochSecond())
                .update();
    }

    @Transactional(readOnly = true)
    public JwtAuthenticationToken authenticate(Jwt token) {
        String tokenId = token.getId();
        if (tokenId == null || token.getClaimAsStringList(AuthService.AUTHORITIES_CLAIM) == null) {
            throw new InvalidBearerTokenException("Token is no longer valid");
        }

        Long revoked = jdbc.sql("""
                        SELECT COUNT(*) FROM revoked_token
                        WHERE token_id = ? AND expires_at_epoch > ?
                        """)
                .param(tokenId)
                .param(Instant.now().getEpochSecond())
                .query(Long.class)
                .single();
        if (revoked > 0) {
            throw new InvalidBearerTokenException("Token has been revoked");
        }

        Account account = jdbc.sql("""
                        SELECT u.employee_id, u.must_change_password
                        FROM app_user u
                        JOIN employee e ON e.employee_id = u.employee_id
                        WHERE u.username = ? AND u.is_enabled = TRUE
                          AND e.employment_status = 'ACTIVE'
                        """)
                .param(token.getSubject())
                .query((rs, rowNum) -> new Account(rs.getLong("employee_id"), rs.getBoolean("must_change_password")))
                .optional()
                .orElseThrow(() -> new InvalidBearerTokenException("Account is not active"));

        boolean tokenRequiresPasswordChange =
                Boolean.TRUE.equals(token.getClaim("password_change_required"));
        if (account.mustChangePassword() != tokenRequiresPasswordChange) {
            throw new InvalidBearerTokenException("Account password state has changed");
        }
        if (account.mustChangePassword()) {
            return new JwtAuthenticationToken(token, List.of(new SimpleGrantedAuthority(PASSWORD_CHANGE_ONLY)));
        }

        List<String> authorities = jdbc.sql("""
                        SELECT r.role_code
                        FROM employee_role_mapping m
                        JOIN role_master r ON r.role_id = m.role_id AND r.is_active = TRUE
                        WHERE m.employee_id = ? AND m.is_active = TRUE
                        UNION
                        SELECT authority
                        FROM vw_employee_permission
                        WHERE employee_id = ?
                        """)
                .params(account.employeeId(), account.employeeId())
                .query(String.class)
                .list();

        List<String> tokenAuthorities = token.getClaimAsStringList(AuthService.AUTHORITIES_CLAIM);
        if (!authorities.containsAll(tokenAuthorities)) {
            throw new InvalidBearerTokenException("Account permissions have changed");
        }

        return new JwtAuthenticationToken(
                token,
                authorities.stream().map(SimpleGrantedAuthority::new).toList()
        );
    }

    private record Account(long employeeId, boolean mustChangePassword) {
    }
}
