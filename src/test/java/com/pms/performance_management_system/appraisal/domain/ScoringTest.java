package com.pms.performance_management_system.appraisal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScoringTest {

    @Test
    void calculatesWeightedCategoryAverage() {
        List<Scoring.Rated> ratings = List.of(
                new Scoring.Rated(1L, new BigDecimal("50"), 4),
                new Scoring.Rated(1L, new BigDecimal("50"), 4),
                new Scoring.Rated(2L, new BigDecimal("30"), 3),
                new Scoring.Rated(2L, new BigDecimal("30"), 4),
                new Scoring.Rated(3L, new BigDecimal("20"), 5)
        );

        assertThat(Scoring.score(ratings)).isEqualByComparingTo("4.05");
    }

    @Test
    void roundsToTwoDecimals() {
        List<Scoring.Rated> ratings = List.of(
                new Scoring.Rated(1L, new BigDecimal("100"), 3)
        );

        assertThat(Scoring.score(ratings)).isEqualByComparingTo("3.00");
    }

    @Test
    void calculatesTheWorkedExampleScoreOfThreePointEightFive() {
        List<Scoring.Rated> ratings = List.of(
                new Scoring.Rated(1L, new BigDecimal("50"), 4),
                new Scoring.Rated(1L, new BigDecimal("50"), 5),
                new Scoring.Rated(2L, new BigDecimal("20"), 3),
                new Scoring.Rated(2L, new BigDecimal("20"), 4),
                new Scoring.Rated(3L, new BigDecimal("30"), 3)
        );

        assertThat(Scoring.score(ratings)).isEqualByComparingTo("3.85");
    }

    @Test
    void unweightedAdditionalCategoryDoesNotChangeTheWeightedScore() {
        List<Scoring.Rated> ratings = List.of(
                new Scoring.Rated(1L, new BigDecimal("60"), 4),
                new Scoring.Rated(2L, new BigDecimal("40"), 3),
                new Scoring.Rated(3L, BigDecimal.ZERO, 5)
        );

        assertThat(Scoring.score(ratings)).isEqualByComparingTo("3.60");
    }

    @Test
    void rejectsEmptyRatings() {
        assertThatThrownBy(() -> Scoring.score(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("At least one rating is required");
    }
}
