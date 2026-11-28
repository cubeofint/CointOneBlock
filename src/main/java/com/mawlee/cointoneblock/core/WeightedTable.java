package com.mawlee.cointoneblock.core;

import java.util.List;
import java.util.Objects;
import java.util.function.IntUnaryOperator;

/** An immutable table; a roll is performed only when a new generation cycle starts. */
public final class WeightedTable<T> {
    public record Entry<T>(T value, int weight) {
        public Entry {
            Objects.requireNonNull(value, "value");
            if (weight <= 0) throw new IllegalArgumentException("Weight must be positive");
        }
    }

    private final List<Entry<T>> entries;
    private final int totalWeight;

    public WeightedTable(List<Entry<T>> entries) {
        if (entries.isEmpty()) throw new IllegalArgumentException("Empty generation table");
        this.entries = List.copyOf(entries);
        int sum = 0;
        for (Entry<T> entry : entries) sum = Math.addExact(sum, entry.weight());
        totalWeight = sum;
    }

    public T roll(IntUnaryOperator nextInt) {
        int roll = nextInt.applyAsInt(totalWeight);
        if (roll < 0 || roll >= totalWeight) throw new IllegalArgumentException("Invalid random result");
        for (Entry<T> entry : entries) {
            if (roll < entry.weight()) return entry.value();
            roll -= entry.weight();
        }
        throw new IllegalStateException("Invalid generation table");
    }

    public List<Entry<T>> entries() { return entries; }
    public int totalWeight() { return totalWeight; }
}
