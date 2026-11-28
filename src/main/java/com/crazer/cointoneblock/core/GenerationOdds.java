package com.crazer.cointoneblock.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Presentation of the actual generator-specific weighted pools. */
public final class GenerationOdds {
    public static <T> List<WeightedTable.Entry<T>> combine(List<WeightedTable.Entry<T>> entries) {
        LinkedHashMap<T, Integer> weights = new LinkedHashMap<>();
        for (var entry : entries) weights.merge(entry.value(), entry.weight(), Math::addExact);
        List<WeightedTable.Entry<T>> result = new ArrayList<>();
        weights.forEach((value, weight) -> result.add(new WeightedTable.Entry<>(value, weight)));
        return List.copyOf(result);
    }

    public static String percent(int weight, int total) {
        if (weight < 0 || total <= 0 || weight > total) throw new IllegalArgumentException("Invalid probability");
        BigDecimal value = BigDecimal.valueOf(weight).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        if (weight > 0 && value.signum() == 0) return "<0.01%";
        return value.stripTrailingZeros().toPlainString() + "%";
    }

    private GenerationOdds() {}
}
