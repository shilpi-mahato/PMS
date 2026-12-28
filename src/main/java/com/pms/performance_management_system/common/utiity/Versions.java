package com.pms.performance_management_system.common.utiity;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import java.util.Objects;

public final class Versions {

    private Versions() {
    }

    public static void check(Long current, Long sent) {

        if (sent == null) {
            throw new BusinessRuleException(
                    "VERSION_REQUIRED",
                    "The version of the record is required."
            );
        }

        if (!Objects.equals(current, sent)) {
            throw new ConflictException(
                    "VERSION_CONFLICT",
                    "This record was changed by someone else. Reload and try again."
            );
        }
    }
}