package com.pms.performance_management_system.authentication;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    public static final int MIN_CHARACTERS = 12;
    public static final int MAX_UTF8_BYTES = 72;
    public static final String MESSAGE =
            "Password must be at least 12 characters and no more than 72 UTF-8 bytes.";

    private PasswordPolicy() {
    }

    public static boolean isValid(String password) {
        return password != null
                && !password.isBlank()
                && password.codePointCount(0, password.length()) >= MIN_CHARACTERS
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_UTF8_BYTES;
    }
}
