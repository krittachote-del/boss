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
    public static final ForgeConfigSpec.DoubleValue PHASE2_SCALE;
    public static final ForgeConfigSpec.IntValue PHASE2_LAST_STANDS;
    public static final ForgeConfigSpec.BooleanValue INFINITY_MODE;
    public static final ForgeConfigSpec.IntValue WORLD_END_PEACE_TICKS;
    public static final ForgeConfigSpec.BooleanValue WORLD_END_ALL_DIMENSIONS;
    public static final ForgeConfigSpec.DoubleValue DRAGON_RADIUS;
    public static final ForgeConfigSpec.DoubleValue PUNCH_RADIUS;
    public static final ForgeConfigSpec.DoubleValue COSMOS_IMPACT_RADIUS;
    public static final ForgeConfigSpec.DoubleValue COSMOS_FINAL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue DOMAIN_RADIUS;
    public static final ForgeConfigSpec.DoubleValue GODPOWER_ERASE_RADIUS;
    public static final ForgeConfigSpec.BooleanValue DOMAIN_SHATTER_BY_CREATIVE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("boss");
        BOSS_SCALE = b.comment("Pehkui BASE scale applied on spawn (10 = ten times bigger).")
                .defineInRange("scale", 10.0, 1.0, 100.0);
        ENGAGE_RANGE = b.comment("Players closer than this (blocks, at scale 10) are attacked.")
                .defineInRange("engageRange", 250.0, 16.0, 1000.0);
        SKILL_COOLDOWN_TICKS = b.comment("Idle ticks between skills.")
                .defineInRange("skillCooldownTicks", 100, 20, 2400);
        PHASE2_SCALE = b.comment("Pehkui BASE scale of the white Phase 2 form.")
                .defineInRange("phase2Scale", 15.0, 1.0, 100.0);
        PHASE2_LAST_STANDS = b.comment("How many times Phase 2 survives a lethal attempt (/kill, discard...) by casting THE WORLD IS END before it really dies.")
                .defineInRange("phase2LastStands", 1, 0, 10);
        INFINITY_MODE = b.comment("true: normal damage never lands (the attacker sees INFINITY). false: damage drains a private HP pool; at 0 the phase ends.")
                .define("infinityMode", true);
        b.pop();

        b.push("skills");
        WORLD_END_PEACE_TICKS = b.comment("Ticks the server stays on Peaceful during THE WORLD IS END before the original difficulty is restored.")
                .defineInRange("worldEndPeaceTicks", 200, 20, 6000);
        WORLD_END_ALL_DIMENSIONS = b.comment("THE WORLD IS END erases entities in every dimension instead of only the boss's one. Blocks are never touched.")
                .define("worldEndAllDimensions", false);
        DRAGON_RADIUS = b.comment("Radius (blocks at scale 10) of the celestial dragon's body.")
                .defineInRange("dragonRadius", 14.0, 1.0, 200.0);
        PUNCH_RADIUS = b.comment("Radius (blocks at scale 10) of the air punch's infinite damage.")
                .defineInRange("punchRadius", 400.0, 10.0, 3000.0);
        COSMOS_IMPACT_RADIUS = b.comment("Radius (blocks at scale 10) of every thrown universe's big bang.")
                .defineInRange("cosmosImpactRadius", 45.0, 5.0, 500.0);
        GODPOWER_ERASE_RADIUS = b.comment("Radius (blocks) of the God Power skill ABSOLUTE ERASURE.").defineInRange("godPowerEraseRadius", 120.0, 5.0, 2000.0);
        DOMAIN_RADIUS = b.comment("Radius (blocks at scale 10) of the Eternal Heaven domain.")
                .defineInRange("domainRadius", 250.0, 20.0, 2000.0);
        DOMAIN_SHATTER_BY_CREATIVE = b.comment("Creative-mode players count as beings beyond the domain's rules and shatter it. "
                        + "Entities in the tag godboss:beyond_domain always do.")
                .define("domainShatterByCreative", false);
        COSMOS_FINAL_RADIUS = b.comment("Radius (blocks at scale 10) of the final big bang of the cosmos skill.")
                .defineInRange("cosmosFinalRadius", 300.0, 10.0, 3000.0);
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
