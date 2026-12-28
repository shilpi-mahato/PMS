package com.pms.performance_management_system.common.utility;



import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.CodedException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.utiity.Versions;
import org.junit.jupiter.api.Test;

class VersionsTest {

    @Test
    void missingVersionIsRejected() {
        assertThatThrownBy(() -> Versions.check(2L, null))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(e -> ((CodedException) e).getCode())
                .isEqualTo("VERSION_REQUIRED");
    }

    @Test
    void staleVersionIsAConflict() {
        assertThatThrownBy(() -> Versions.check(2L, 1L))
                .isInstanceOf(ConflictException.class)
                .extracting(e -> ((CodedException) e).getCode())
                .isEqualTo("VERSION_CONFLICT");
    }

    @Test
    void currentVersionPasses() {
        assertThatCode(() -> Versions.check(2L, 2L))
                .doesNotThrowAnyException();
    }
}