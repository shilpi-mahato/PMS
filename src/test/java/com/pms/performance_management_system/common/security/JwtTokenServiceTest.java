package com.pms.performance_management_system.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

class JwtTokenServiceTest {

    private JdbcTemplate jdbc;
    private JwtTokenService service;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:jwt_" + UUID.randomUUID() + ";MODE=MYSQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE revoked_token (token_id VARCHAR(36) PRIMARY KEY, expires_at_epoch BIGINT NOT NULL)");
        jdbc.execute("CREATE TABLE app_user (username VARCHAR(100), employee_id BIGINT, is_enabled BOOLEAN, must_change_password BOOLEAN)");
        jdbc.execute("CREATE TABLE employee (employee_id BIGINT, employment_status VARCHAR(20))");
        jdbc.execute("CREATE TABLE employee_role_mapping (employee_id BIGINT, role_id BIGINT, is_active BOOLEAN)");
        jdbc.execute("CREATE TABLE role_master (role_id BIGINT, role_code VARCHAR(100), is_active BOOLEAN)");
        jdbc.execute("CREATE TABLE employee_permission (employee_id BIGINT, authority VARCHAR(100))");
        jdbc.execute("CREATE VIEW vw_employee_permission AS SELECT employee_id, authority FROM employee_permission");
        jdbc.update("INSERT INTO app_user VALUES ('hr', 1, TRUE, FALSE)");
        jdbc.update("INSERT INTO employee VALUES (1, 'ACTIVE')");
        jdbc.update("INSERT INTO role_master VALUES (1, 'HR_ADMIN', TRUE)");
        jdbc.update("INSERT INTO employee_role_mapping VALUES (1, 1, TRUE)");
        jdbc.update("INSERT INTO employee_permission VALUES (1, 'CYCLES:VIEW')");
        service = new JwtTokenService(JdbcClient.create(dataSource));
    }

    @Test
    void rejectsRevokedTokens() {
        Jwt token = token();
        service.revoke(token);

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    void rejectsRevocationWhenTokenHasNoId() {
        Jwt token = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        assertThatThrownBy(() -> service.revoke(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Token cannot be revoked");
    }

    @Test
    void rejectsRevocationWhenTokenHasNoExpiry() {
        Jwt token = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .claim("jti", UUID.randomUUID().toString())
                .build();

        assertThatThrownBy(() -> service.revoke(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Token cannot be revoked");
    }

    @Test
    void rejectsAuthenticationWhenTokenHasNoId() {
        Jwt token = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .claim("authorities", List.of("HR_ADMIN"))
                .build();

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Token is no longer valid");
    }

    @Test
    void rejectsAuthenticationWhenAuthoritiesClaimIsMissing() {
        Jwt token = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .claim("jti", UUID.randomUUID().toString())
                .build();

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Token is no longer valid");
    }

    @Test
    void removesExpiredRevocationsBeforeStoringCurrentTokenRevocation() {
        String expiredId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO revoked_token VALUES (?, ?)", expiredId, Instant.now().getEpochSecond() - 1);
        Jwt current = token();

        service.revoke(current);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM revoked_token WHERE token_id = ?", Integer.class, expiredId))
                .isZero();
        assertThatThrownBy(() -> service.authenticate(current))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    void rejectsTokensAfterAnAuthorityIsRemoved() {
        Jwt token = token();
        assertThat(service.authenticate(token).getAuthorities())
                .extracting("authority")
                .containsExactlyInAnyOrder("HR_ADMIN", "CYCLES:VIEW");

        jdbc.update("DELETE FROM employee_role_mapping WHERE employee_id = 1");
        jdbc.update("DELETE FROM employee_permission WHERE employee_id = 1");

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessageContaining("permissions have changed");
    }

    @Test
    void restrictsFirstLoginTokensToPasswordChange() {
        jdbc.update("UPDATE app_user SET must_change_password = TRUE WHERE username = 'hr'");
        Jwt token = token(true);

        assertThat(service.authenticate(token).getAuthorities())
                .extracting("authority")
                .containsExactly(JwtTokenService.PASSWORD_CHANGE_ONLY);
    }

    @Test
    void rejectsTokensWhenPasswordResetStateChanges() {
        Jwt token = token();
        jdbc.update("UPDATE app_user SET must_change_password = TRUE WHERE username = 'hr'");

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessageContaining("password state has changed");
    }

    @Test
    void rejectsTokensAfterTheAccountIsDisabled() {
        Jwt token = token();
        jdbc.update("UPDATE app_user SET is_enabled = FALSE WHERE username = 'hr'");

        assertThatThrownBy(() -> service.authenticate(token))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessageContaining("Account is not active");
    }

    private Jwt token() {
        return token(false);
    }

    private Jwt token(boolean passwordChangeRequired) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("hr")
                .claim("jti", UUID.randomUUID().toString())
                .claim("authorities", List.of("HR_ADMIN", "CYCLES:VIEW"))
                .claim("password_change_required", passwordChangeRequired)
                .issuedAt(now.minusSeconds(1))
                .expiresAt(now.plusSeconds(60))
                .build();
    }
}
