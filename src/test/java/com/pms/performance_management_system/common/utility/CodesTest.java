package com.pms.performance_management_system.common.utility;


import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.common.utiity.Codes;
import org.junit.jupiter.api.Test;

class CodesTest {

    @Test
    void codesAreUpperCaseAndFitTheColumn() {
        String code = Codes.newCode();

        assertThat(code)
                .hasSize(13)
                .isEqualTo(code.toUpperCase());

        assertThat(code).isNotEqualTo(Codes.newCode());
    }
}

