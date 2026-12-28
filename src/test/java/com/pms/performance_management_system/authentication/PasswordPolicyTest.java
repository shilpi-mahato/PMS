package com.pms.performance_management_system.authentication;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsExactly12Characters() {
        assertThat(PasswordPolicy.isValid("Abcdefgh1234")).isTrue();
    }

    @Test
    void countsUnicodeCodePointsAsCharacters() {
        assertThat(PasswordPolicy.isValid("\uD83D\uDE00".repeat(12))).isTrue();
    }

    @Test
    void rejectsPasswordsShorterThan12Characters() {
        assertThat(PasswordPolicy.isValid("Abcdefgh123")).isFalse();
    }

    @Test
    void acceptsExactly72Utf8Bytes() {
        assertThat(PasswordPolicy.isValid("\u00E9".repeat(36))).isTrue();
    }

    @Test
    void rejectsPasswordsOver72Utf8Bytes() {
        assertThat(PasswordPolicy.isValid("\uD83D\uDE00".repeat(19))).isFalse();
    }

    @Test
    void rejectsBlankPasswords() {
        assertThat(PasswordPolicy.isValid("            ")).isFalse();
    }

    @Test
    void rejectsNullPasswords() {
        assertThat(PasswordPolicy.isValid(null)).isFalse();
    }
}
