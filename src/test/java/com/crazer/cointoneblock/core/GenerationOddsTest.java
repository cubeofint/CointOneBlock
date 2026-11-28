package com.crazer.cointoneblock.core;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GenerationOddsTest {
    @Test void duplicateBlockEntriesShowTheirCombinedProbability() {
        var combined = GenerationOdds.combine(List.of(new WeightedTable.Entry<>("stone", 30),
                new WeightedTable.Entry<>("dirt", 10), new WeightedTable.Entry<>("stone", 60)));
        assertEquals(List.of(new WeightedTable.Entry<>("stone", 90), new WeightedTable.Entry<>("dirt", 10)), combined);
        assertEquals("90%", GenerationOdds.percent(combined.get(0).weight(), 100));
    }

    @Test void gasChanceUsesTheGasGeneratorsPool() {
        ResourceReward hydrogen = new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 1000);
        ResourceReward oxygen = new ResourceReward(ResourceReward.Kind.GAS, "mekanism:oxygen", 1000);
        var resources = new WeightedTable<>(List.of(new WeightedTable.Entry<>(hydrogen, 70), new WeightedTable.Entry<>(oxygen, 30)));
        assertEquals("70%", GenerationOdds.percent(70, resources.totalWeight()));
        assertEquals("30%", GenerationOdds.percent(30, resources.totalWeight()));
    }

    @Test void differentResourceAmountsRemainDistinctOutcomes() {
        var combined = GenerationOdds.combine(List.of(
                new WeightedTable.Entry<>(new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 500), 5),
                new WeightedTable.Entry<>(new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 1000), 10)));
        assertEquals(2, combined.size());
    }

    @Test void tinyChancesAreNotShownAsZero() {
        assertEquals("<0.01%", GenerationOdds.percent(1, 1_000_000));
        assertEquals("12.5%", GenerationOdds.percent(1, 8));
        assertEquals("33.33%", GenerationOdds.percent(1, 3));
        assertEquals("0%", GenerationOdds.percent(0, 100));
    }
}
