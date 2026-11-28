package com.crazer.cointoneblock;

import net.minecraftforge.common.ForgeConfigSpec;

/** Shared by all COINT OneBlock screens; contains no client-only Minecraft classes. */
public final class ClientOptions {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue MOTION_FX;
    public static final ForgeConfigSpec.BooleanValue AMBIENT_FX;
    public static final ForgeConfigSpec.BooleanValue PAGE_ANIMATION;
    public static final ForgeConfigSpec.DoubleValue FONT_SCALE;
    public static final ForgeConfigSpec.ConfigValue<String> FONT_FAMILY;

    static {
        var builder = new ForgeConfigSpec.Builder();
        builder.push("interface");
        MOTION_FX = builder.define("motionFx", true);
        AMBIENT_FX = builder.define("ambientFx", true);
        PAGE_ANIMATION = builder.define("pageAnimation", true);
        FONT_SCALE = builder.defineInRange("fontScale", 1.0, 0.85, 1.15);
        FONT_FAMILY = builder.comment("alumni or inter; applies to headings and body text.")
                .define("fontFamily", "alumni", value -> "alumni".equals(value) || "inter".equals(value));
        builder.pop();
        SPEC = builder.build();
    }

    private ClientOptions() {}
}
