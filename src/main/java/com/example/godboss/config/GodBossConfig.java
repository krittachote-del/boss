package com.example.godboss.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class GodBossConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue BOSS_SCALE;
    public static final ForgeConfigSpec.DoubleValue ENGAGE_RANGE;
    public static final ForgeConfigSpec.DoubleValue SPATIAL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue BEAM_RANGE;
    public static final ForgeConfigSpec.DoubleValue BEAM_RADIUS;
    public static final ForgeConfigSpec.DoubleValue ULTIMATE_RADIUS;
    public static final ForgeConfigSpec.IntValue SKILL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.BooleanValue ERASE_PLAYERS;
    public static final ForgeConfigSpec.BooleanValue ERASE_NON_LIVING;
    public static final ForgeConfigSpec.BooleanValue RENDER_SCALE_FALLBACK;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("boss");
        BOSS_SCALE = b.comment("Pehkui BASE scale applied on spawn (10 = ten times bigger).")
                .defineInRange("scale", 10.0, 1.0, 100.0);
        ENGAGE_RANGE = b.comment("Players closer than this (blocks, at scale 10) are attacked.")
                .defineInRange("engageRange", 250.0, 16.0, 1000.0);
        SKILL_COOLDOWN_TICKS = b.comment("Idle ticks between skills.")
                .defineInRange("skillCooldownTicks", 100, 20, 2400);
        b.pop();

        b.push("skills");
        SPATIAL_RADIUS = b.comment("Radius (blocks at scale 10) of the 'spatial rip' erasure.")
                .defineInRange("spatialRadius", 120.0, 1.0, 1000.0);
        BEAM_RANGE = b.comment("Length (blocks at scale 10) of the code-overwrite beam.")
                .defineInRange("beamRange", 220.0, 1.0, 1000.0);
        BEAM_RADIUS = b.comment("Radius (blocks at scale 10) of the beam. Targets are tested by line-distance maths, not by hitbox.")
                .defineInRange("beamRadius", 8.0, 0.5, 100.0);
        ULTIMATE_RADIUS = b.comment("Radius (blocks at scale 10) of the ultimate 'erase existence' skill.")
                .defineInRange("ultimateRadius", 250.0, 1.0, 2000.0);
        ERASE_PLAYERS = b.comment("Players are killed with an invulnerability-bypassing damage source (they are never discarded, "
                        + "because discarding a connected player corrupts the session).")
                .define("erasePlayers", true);
        ERASE_NON_LIVING = b.comment("Also discard non-living entities (items, minecarts, projectiles...).")
                .define("eraseNonLiving", false);
        b.pop();

        b.push("client");
        RENDER_SCALE_FALLBACK = b.comment("Set to true ONLY if the boss renders at normal size although Pehkui scaled it. "
                        + "Makes the renderer apply the scale itself.")
                .define("renderScaleFallback", false);
        b.pop();
        SPEC = b.build();
    }

    private GodBossConfig() {}
}
