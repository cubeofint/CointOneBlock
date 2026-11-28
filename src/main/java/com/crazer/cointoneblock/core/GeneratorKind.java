package com.crazer.cointoneblock.core;

public enum GeneratorKind {
    BLOCK, FLUID, GAS;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
