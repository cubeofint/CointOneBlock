package com.crazer.cointoneblock.core;

import java.util.Objects;

public record ResourceReward(Kind kind, String id, int amount) {
    public enum Kind { NONE, FLUID, GAS }
    public static final ResourceReward NONE = new ResourceReward(Kind.NONE, "", 0);

    public ResourceReward {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        if (kind == Kind.NONE) {
            if (amount != 0 || !id.isEmpty()) throw new IllegalArgumentException("NONE cannot contain resources");
        } else if (id.isBlank() || amount < 1 || amount > 32_000) {
            throw new IllegalArgumentException("Resource amount must be between 1 and 32000");
        }
    }
}
