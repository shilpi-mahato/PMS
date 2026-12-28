package com.pms.performance_management_system.common.utility;

import static org.assertj.core.api.Assertions.assertThat;

import com.pms.performance_management_system.common.utiity.Paging;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class PagingTest {

    @Test
    void sizeAndPageAreKeptInRange() {
        assertThat(Paging.of(-5, 5_000, Sort.unsorted()).getPageNumber())
                .isZero();

        assertThat(Paging.of(0, 5_000, Sort.unsorted()).getPageSize())
                .isEqualTo(Paging.MAX_SIZE);

        assertThat(Paging.of(0, 0, Sort.unsorted()).getPageSize())
                .isEqualTo(1);
    }
}