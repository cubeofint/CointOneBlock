package com.crazer.cointoneblock.core;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class GenerationTest {
    private static final GenerationPlan WATER = new GenerationPlan("minecraft:stone",
            new ResourceReward(ResourceReward.Kind.FLUID, "minecraft:water", 1000));

    @Test void exactWeightBoundaries() {
        var table = new WeightedTable<>(List.of(new WeightedTable.Entry<>("dirt", 45),
                new WeightedTable.Entry<>("log", 30), new WeightedTable.Entry<>("clay", 25)));
        int dirt = 0, log = 0, clay = 0;
        for (int i = 0; i < 100; i++) {
            final int roll = i;
            switch (table.roll(bound -> { assertEquals(100, bound); return roll; })) {
                case "dirt" -> dirt++;
                case "log" -> log++;
                case "clay" -> clay++;
                default -> fail();
            }
        }
        assertEquals(45, dirt);
        assertEquals(30, log);
        assertEquals(25, clay);
    }

    @Test void blockedCycleDoesNotRerollOrAdvanceAgainAfterRestore() {
        AtomicInteger rolls = new AtomicInteger();
        CycleLedger ledger = new CycleLedger(63, true, null);
        GenerationPlan pending = ledger.prepare(cycle -> {
            assertEquals(64, cycle);
            rolls.incrementAndGet();
            return WATER;
        });
        for (int i = 0; i < 1000; i++) assertSame(pending, ledger.prepare(cycle -> { fail("Rerolled a blocked reward"); return WATER; }));
        CycleLedger restored = new CycleLedger(ledger.mined(), ledger.initialized(), ledger.pending());
        assertEquals(WATER, restored.prepare(cycle -> { fail("Rerolled after reload"); return WATER; }));
        assertEquals(64, restored.mined());
        assertEquals(1, rolls.get());
        restored.commit();
        restored.prepare(cycle -> { assertEquals(65, cycle); return WATER; });
        assertEquals(65, restored.mined());
    }

    @Test void firstBlockDoesNotCountAsMined() {
        CycleLedger ledger = new CycleLedger();
        ledger.prepare(cycle -> { assertEquals(0, cycle); return new GenerationPlan("minecraft:dirt", ResourceReward.NONE); });
        assertEquals(0, ledger.mined());
        ledger.commit();
        ledger.prepare(cycle -> WATER);
        assertEquals(1, ledger.mined());
    }

    @Test void failedSelectionDoesNotAdvanceProgress() {
        CycleLedger ledger = new CycleLedger(123, true, null);
        assertThrows(IllegalArgumentException.class, () -> ledger.prepare(cycle -> { throw new IllegalArgumentException(); }));
        assertEquals(123, ledger.mined());
        assertNull(ledger.pending());
    }

    @Test void invalidDataIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new WeightedTable<>(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new WeightedTable.Entry<>("stone", 0));
        assertThrows(ArithmeticException.class, () -> new WeightedTable<>(List.of(
                new WeightedTable.Entry<>("stone", Integer.MAX_VALUE), new WeightedTable.Entry<>("dirt", 1))));
        assertThrows(IllegalArgumentException.class, () -> new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 32_001));
        assertThrows(IllegalArgumentException.class, () -> new CycleLedger(10, false, WATER));
    }

    @Test void exhaustedCounterCannotWrapAndUnlockEarlyStages() {
        CycleLedger ledger = new CycleLedger(Long.MAX_VALUE, true, null);
        assertThrows(ArithmeticException.class, () -> ledger.prepare(cycle -> WATER));
        assertEquals(Long.MAX_VALUE, ledger.mined());
        assertNull(ledger.pending());
    }
}
