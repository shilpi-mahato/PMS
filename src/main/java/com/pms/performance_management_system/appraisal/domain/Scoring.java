package com.pms.performance_management_system.appraisal.domain;


import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Weighted score: average the ratings in each category, apply the weightage, add up. */
public final class Scoring {

    public record Rated(long categoryId, BigDecimal weightage, int rating) {
    }

    private Scoring() {
    }

    public static BigDecimal score(List<Rated> ratings) {
        if (ratings.isEmpty()) {
            throw new IllegalArgumentException("At least one rating is required");
        }
        Map<Long, List<Rated>> byCategory = new LinkedHashMap<>();
        ratings.forEach(r -> byCategory.computeIfAbsent(r.categoryId(), k -> new ArrayList<>()).add(r));

        BigDecimal total = BigDecimal.ZERO;
        for (List<Rated> category : byCategory.values()) {
            BigDecimal sum = BigDecimal.valueOf(category.stream().mapToInt(Rated::rating).sum());
            BigDecimal average = sum.divide(BigDecimal.valueOf(category.size()), 10, RoundingMode.HALF_UP);
            total = total.add(average.multiply(category.get(0).weightage()).movePointLeft(2));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
