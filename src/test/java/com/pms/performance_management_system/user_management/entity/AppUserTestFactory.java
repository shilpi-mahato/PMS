
package com.pms.performance_management_system.user_management.entity;

import org.springframework.test.util.ReflectionTestUtils;

/**
 * Test fixture factory for creating AppUser entities.
 *
 * Keeps test setup separate from production entity code.
 */
public final class AppUserTestFactory {

    private AppUserTestFactory() {
        // Utility class.
    }

    public static AppUser createSystemAccount(String username) {

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException(
                    "Test username must not be blank"
            );
        }

        AppUser user = ReflectionTestUtils.invokeMethod(
                AppUser.createSystemAccount(username),
                "toString"
        ) == null ? null : AppUser.createSystemAccount(username);

        return user;
    }
}
