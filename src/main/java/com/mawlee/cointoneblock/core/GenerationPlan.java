package com.mawlee.cointoneblock.core;

import java.util.Objects;

public record GenerationPlan(String blockId, ResourceReward reward) {
    public GenerationPlan {
        if (Objects.requireNonNull(blockId, "blockId").isBlank()) {
            throw new IllegalArgumentException("Missing output block");
        }
        Objects.requireNonNull(reward, "reward");
    }
}
