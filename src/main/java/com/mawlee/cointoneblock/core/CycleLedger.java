package com.mawlee.cointoneblock.core;

import java.util.Objects;
import java.util.function.LongFunction;

/**
 * The pending plan is durable: full storage, pause, and reload cannot reroll it.
 * The initial world block is free; every subsequent missing output starts one cycle.
 */
public final class CycleLedger {
    private long mined;
    private boolean initialized;
    private GenerationPlan pending;

    public CycleLedger() { this(0, false, null); }

    public CycleLedger(long mined, boolean initialized, GenerationPlan pending) {
        if (mined < 0 || (!initialized && mined != 0)) {
            throw new IllegalArgumentException("Invalid saved progression");
        }
        this.mined = mined;
        this.initialized = initialized;
        this.pending = pending;
    }

    public GenerationPlan prepare(LongFunction<GenerationPlan> factory) {
        if (pending == null) {
            long next = initialized ? Math.addExact(mined, 1) : 0;
            GenerationPlan selected = Objects.requireNonNull(factory.apply(next));
            mined = next;
            pending = selected;
        }
        return pending;
    }

    public void commit() {
        if (pending == null) throw new IllegalStateException("No pending generation");
        initialized = true;
        pending = null;
    }

    public long mined() { return mined; }
    public boolean initialized() { return initialized; }
    public GenerationPlan pending() { return pending; }
}
