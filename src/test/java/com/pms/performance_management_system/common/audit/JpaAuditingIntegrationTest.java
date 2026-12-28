
package com.pms.performance_management_system.common.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.user_management.entity.AppUser;
import com.pms.performance_management_system.user_management.entity.AppUserTestFactory;

import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JpaAuditingIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private SystemAuditorContext systemAuditorContext;

    @BeforeEach
    void seedSystemAccount() {
        jdbc.sql("""
                        INSERT INTO app_user
                            (username, password_hash, account_type, employee_id, is_enabled,
                             must_change_password, created_at, modified_at)
                        VALUES
                            ('SYSTEM_JOB', '{disabled}', 'SYSTEM', NULL, FALSE, FALSE,
                             CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """)
                .update();
    }

    @Test
    void shouldPopulateCreationAndModificationAuditFields() {

        Long systemUserId = jdbc.sql("""
                        SELECT user_id
                        FROM app_user
                        WHERE username = 'SYSTEM_JOB'
                        """)
                .query(Long.class)
                .optional()
                .orElseThrow(() ->
                        new IllegalStateException(
                                "SYSTEM_JOB account is missing"
                        ));

        systemAuditorContext.execute(() -> {

            AppUser user =
                    AppUserTestFactory.createSystemAccount(
                            "audit.integration.test"
                    );

            entityManager.persist(user);
            entityManager.flush();

            // Verify creation audit fields.
            assertThat(user.getId()).isNotNull();
            assertThat(user.getCreatedAt()).isNotNull();
            assertThat(user.getCreatedBy()).isEqualTo(systemUserId);
            assertThat(user.getModifiedAt()).isNotNull();
            assertThat(user.getModifiedBy()).isEqualTo(systemUserId);

            Long userId = user.getId();

// Clear persistence context and reload from database.
            entityManager.clear();

            AppUser persistedUser =
                    entityManager.find(AppUser.class, userId);

            assertThat(persistedUser).isNotNull();

// Capture database-normalized audit values.
            LocalDateTime originalCreatedAt =
                    persistedUser.getCreatedAt();

            Long originalCreatedBy =
                    persistedUser.getCreatedBy();

            // Change a persistent field to trigger an update.
            ReflectionTestUtils.setField(
                    persistedUser,
                    "username",
                    "audit.integration.updated"
            );

            entityManager.flush();

            // Creation metadata must remain unchanged.
            assertThat(persistedUser.getCreatedAt())
                    .isEqualTo(originalCreatedAt);

            assertThat(persistedUser.getCreatedBy())
                    .isEqualTo(originalCreatedBy);

            // Modification metadata must be populated.
            assertThat(persistedUser.getModifiedAt())
                    .isNotNull();

            assertThat(persistedUser.getModifiedBy())
                    .isEqualTo(systemUserId);
        });
    }
}
