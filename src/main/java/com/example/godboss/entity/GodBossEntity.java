package com.example.godboss.entity;

import com.example.godboss.client.ClientHooks;
import com.example.godboss.compat.PehkuiCompat;
import com.example.godboss.config.GodBossConfig;
import com.example.godboss.skill.DomainManager;
import com.example.godboss.skill.ErasureSkill;
import com.example.godboss.skill.WorldEndSkill;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The God-tier boss, two phases.
 *
 * PHASE 1 (golden): normal damage never lands (the attacker sees INFINITY). Any LETHAL attempt - /kill, discard(),
 * remove(KILLED), HP set to 0, a bypass-invulnerability damage type - is intercepted: the entity is NOT removed,
 * the death cutscene plays (kneel, fall, dissolve, "IS DEATH??", "NO!!!!") and it becomes PHASE 2.
 *
 * PHASE 2 (white, bigger): new powers (celestial dragon, air punch, cosmos). The first lethal attempt(s) are answered
 * with THE WORLD IS END; the next one is the real death (OH NO, THE END IS COMING, the eye, TO BE CONTINUE...).
 *
 * Protection design (see README): the real HP lives in a private field, every removal path is overridden, and all
 * state changes are forced onto the server thread. {@link net.minecraft.world.entity.Entity#setRemoved} is final and
 * cannot be overridden without a Mixin - this is the one gap, documented in the README.
 */
public class GodBossEntity extends Monster implements GeoEntity, com.example.godboss.api.IRemovalGuard {
    public static final int SPAWN = 0, IDLE = 1, SPATIAL = 2, BEAM = 3, ULTIMATE = 4, DEATH = 5, TRANSFORM = 6,
            WORLD_END = 7, FINAL = 8, DRAGON = 9, PUNCH = 10, COSMOS = 11, DOMAIN = 12, DOMAIN_BREAK = 13;

    public static final int SPAWN_TICKS = 120;
    public static final int SPATIAL_TICKS = 60, SPATIAL_HIT_TICK = 30;
    public static final int BEAM_TICKS = 70, BEAM_START_TICK = 20, BEAM_END_TICK = 60;
    public static final int ULTIMATE_TICKS = 110, ULTIMATE_HIT_TICK = 88;
    public static final int DEATH_TICKS = 270, TRANSFORM_TICKS = 240;
    public static final int WORLD_END_TICKS = 280, WORLD_END_HIT_TICK = 200;
    public static final int FINAL_TICKS = 440;
    public static final int DRAGON_TICKS = 400, DRAGON_RIFT_TICK = 20, DRAGON_SPAWN_TICK = 80;
    public static final int PUNCH_TICKS = 140, PUNCH_HIT_TICK = 40;
    public static final int COSMOS_TICKS = 560;
    public static final int DOMAIN_TICKS = 720, DOMAIN_OPEN_TICK = 40, DOMAIN_ACTIVE_TICK = 130, DOMAIN_DISSOLVE_TICK = 620, DOMAIN_CLOSE_TICK = 660;
    public static final int DOMAIN_BREAK_TICKS = 100;

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.INT);
    /** (attackerId + 1) << 8 | hitCounter - changes on every hit so the attacker's client can flash "INFINITY". */
    private static final EntityDataAccessor<Integer> DATA_HIT = SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.INT);

    /** Present when this boss is a God Power avatar: the player it follows and whose look direction aims its skills. */
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER = SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final RawAnimation ANIM_SPAWN = RawAnimation.begin().thenPlay("animation.boss.spawn");
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.boss.idle");
    private static final RawAnimation ANIM_SPATIAL = RawAnimation.begin().thenPlay("animation.boss.attack_spatial");
    private static final RawAnimation ANIM_BEAM = RawAnimation.begin().thenPlay("animation.boss.attack_beam");
    private static final RawAnimation ANIM_ULTIMATE = RawAnimation.begin().thenPlay("animation.boss.attack_ultimate");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.boss.death");
    private static final RawAnimation ANIM_TRANSFORM = RawAnimation.begin().thenPlayAndHold("animation.boss.transform");
    private static final RawAnimation ANIM_WORLD_END = RawAnimation.begin().thenPlayAndHold("animation.boss.world_end");
    private static final RawAnimation ANIM_FINAL = RawAnimation.begin().thenPlayAndHold("animation.boss.final_death");
    private static final RawAnimation ANIM_DRAGON = RawAnimation.begin().thenPlayAndHold("animation.boss.summon_dragon");
    private static final RawAnimation ANIM_PUNCH = RawAnimation.begin().thenPlayAndHold("animation.boss.air_punch");
    private static final RawAnimation ANIM_COSMOS = RawAnimation.begin().thenPlayAndHold("animation.boss.cosmos");
    private static final RawAnimation ANIM_DOMAIN = RawAnimation.begin().thenPlayAndHold("animation.boss.domain");
    private static final RawAnimation ANIM_DOMAIN_BREAK = RawAnimation.begin().thenPlayAndHold("animation.boss.domain_break");

    private record Scheduled(int atTick, Runnable task) {}

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.godboss.god_boss"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private final List<Scheduled> scheduled = new ArrayList<>();

    // ---- private truth (other mods can poke SynchedEntityData / attributes; none of it is trusted)
    private float bossHealth = 1024.0F;
    private int stateTicks;
    private int cooldown = 40;
    private int skillCounter;
    private int hitCounter;
    private int lastStands;
    private int worldEndCooldown;
    private int domainCooldown;
    private boolean scaleApplied;
    /** True only while the final death / /godboss forceremove runs; every protection is bypassed solely for that. */
    private boolean allowRemoval;
    private Vec3 beamDir = new Vec3(0, 0, 1);
    private Vec3 aimPoint = Vec3.ZERO;
    private Vec3 riftPos = Vec3.ZERO;
    private Vec3 domainCenter = Vec3.ZERO;
    private SkillFxEntity domainFx;
    private boolean domainActive;
    private boolean discardOnLoad;

    public GodBossEntity(EntityType<? extends GodBossEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.noCulling = true;          // the sky circle is far outside the hitbox - never frustum-cull the model
        this.setNoGravity(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Vanilla clamps MAX_HEALTH to 1024. Real invulnerability comes from the overrides below, not from HP.
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024.0)
                .add(Attributes.FOLLOW_RANGE, 256.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 1000.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    // ------------------------------------------------------------------ synced state

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, SPAWN);
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_HIT, 0);
        this.entityData.define(DATA_OWNER, Optional.empty());
    }

    public int getState() { return this.entityData.get(DATA_STATE); }
    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public int getStateTicks() { return stateTicks; }

    public static boolean isCutscene(int state) {
        return state == DEATH || state == TRANSFORM || state == WORLD_END || state == FINAL
                || state == DRAGON || state == PUNCH || state == COSMOS || state == DOMAIN || state == DOMAIN_BREAK;
    }

    public boolean inCutscene() { return isCutscene(getState()); }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.stateTicks = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE.equals(key)) this.stateTicks = 0;   // the client keeps its own timeline for cutscenes
        if (DATA_HIT.equals(key) && this.level().isClientSide) {
            int attackerId = (this.entityData.get(DATA_HIT) >> 8) - 1;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onBossHit(attackerId));
        }
    }

    /** Distances in the config are for scale x10; they follow the actual Pehkui scale. */
    public double getRangeFactor() {
        return PehkuiCompat.isAvailable() ? Math.max(0.1, PehkuiCompat.getBaseScale(this) / 10.0) : 1.0;
    }

    private double power() { return getPhase() == 2 ? 1.5 : 1.0; }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        this.stateTicks++;
        if (this.level() instanceof ServerLevel server) serverTick(server);
    }

    private void serverTick(ServerLevel level) {
        if (discardOnLoad) { forceRemove(); return; }              // avatars are never restored from disk
        if (isAvatar() && !avatarFollowOwner(level)) return;
        if (!scaleApplied) {
            PehkuiCompat.setBaseScale(this, GodBossConfig.BOSS_SCALE.get().floatValue());
            scaleApplied = true;
        }
        if (!allowRemoval && super.getHealth() < getMaxHealth()) super.setHealth(Math.max(1.0F, bossHealth));
        setDeltaMovement(Vec3.ZERO);                     // never pushed, knocked back or carried away
        if (tickCount % 20 == 0) removeAllEffects();     // status effects can never stick
        runScheduled();

        switch (getState()) {
            case SPAWN -> {
                if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 10.0F, 0.5F);
                if (stateTicks >= SPAWN_TICKS) enterIdle();
            }
            case IDLE -> { if (!isAvatar()) idleTick(level); }
            case SPATIAL -> spatialTick(level);
            case BEAM -> beamTick(level);
            case ULTIMATE -> ultimateTick(level);
            case DEATH -> deathTick(level);
            case TRANSFORM -> transformTick(level);
            case WORLD_END -> worldEndTick(level);
            case FINAL -> finalTick(level);
            case DRAGON -> dragonTick(level);
            case PUNCH -> punchTick(level);
            case COSMOS -> cosmosTick(level);
            case DOMAIN -> domainTick(level);
            case DOMAIN_BREAK -> domainBreakTick(level);
            default -> enterIdle();
        }
        bossEvent.setProgress(getPhase() == 2 ? 1.0F : Mth.clamp(bossHealth / getMaxHealth(), 0.0F, 1.0F));
    }

    // ---- tiny scheduler: tasks run on this entity's own tick, on the server thread
    private void schedule(int delayTicks, Runnable task) { scheduled.add(new Scheduled(tickCount + delayTicks, task)); }

    private void runScheduled() {
        if (scheduled.isEmpty()) return;
        List<Scheduled> due = new ArrayList<>();
        for (Scheduled s : scheduled) if (s.atTick() <= tickCount) due.add(s);
        scheduled.removeAll(due);                        // tasks may schedule new tasks: we iterate a copy
        for (Scheduled s : due) {
            try { s.task().run(); } catch (RuntimeException ex) { com.example.godboss.GodBossMod.LOGGER.error("Scheduled boss task failed", ex); }
        }
    }

    private void enterIdle() {
        setState(IDLE);
        cooldown = (int) (GodBossConfig.SKILL_COOLDOWN_TICKS.get() * (getPhase() == 2 ? 0.6 : 1.0));
    }

    private Player findTarget(ServerLevel level) {
        if (isAvatar()) return null;                               // an avatar is aimed by its owner, not by AI
        double range = GodBossConfig.ENGAGE_RANGE.get() * getRangeFactor();
        return level.getNearestPlayer(getX(), getY(), getZ(), range, e -> e instanceof Player p && p.isAlive() && !p.isSpectator());
    }

    private void face(Vec3 p) {
        float yaw = (float) (Mth.atan2(p.z - getZ(), p.x - getX()) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYHeadRot(yaw);
        this.yBodyRot = yaw;
    }

    private Vec3 forward() { return Vec3.directionFromRotation(0, getYRot()); }
    private Vec3 chest() { return position().add(0, getBbHeight() * 0.62, 0); }

    private void idleTick(ServerLevel level) {
        Player target = findTarget(level);
        if (target != null) face(target.position());
        if (worldEndCooldown > 0) worldEndCooldown--;
        if (domainCooldown > 0) domainCooldown--;
        if (cooldown > 0) { cooldown--; return; }
        if (target == null) return;
        skillCounter++;
        int next;
        if (getPhase() == 1) {
            next = skillCounter % 4 == 0 ? ULTIMATE : (random.nextBoolean() ? SPATIAL : BEAM);
        } else if (worldEndCooldown <= 0 && random.nextInt(8) == 0) {
            next = WORLD_END;                                           // also fired whenever a lethal attempt hits Phase 2
        } else if (domainCooldown <= 0 && random.nextInt(10) == 0) {
            next = DOMAIN;                                              // the final move, rare
        } else if (skillCounter % 5 == 0) {
            next = ULTIMATE;
        } else {
            next = switch (random.nextInt(5)) { case 0 -> SPATIAL; case 1 -> BEAM; case 2 -> DRAGON; case 3 -> PUNCH; default -> COSMOS; };
        }
        if (next == WORLD_END) beginWorldEnd(); else setState(next);
        if (random.nextInt(3) == 0 && target instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable("chat.type.text",
                    Component.translatable(getPhase() == 2 ? "entity.godboss.god_boss.phase2" : "entity.godboss.god_boss").withStyle(ChatFormatting.GOLD),
                    Component.translatable("godboss.taunt." + (1 + random.nextInt(6)))));
        }
    }

    // ---- skill 1: spatial rip - everything around the boss is erased
    private void spatialTick(ServerLevel level) {
        double radius = GodBossConfig.SPATIAL_RADIUS.get() * getRangeFactor() * power();
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        if (stateTicks == SPATIAL_HIT_TICK) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 16.0F, 0.4F);
            ErasureSkill.sphere(this, level, center, radius);
            SkillFxEntity.spawn(level, SkillFxEntity.SHOCKWAVE, center, 1.0F, (float) (radius / 2.6), 20, 30, 10);
        }
        if (stateTicks >= SPATIAL_TICKS) enterIdle();
    }

    // ---- skill 2: beam - the right arm points forward, targets on the ray are overwritten
    private void beamTick(ServerLevel level) {
        if (stateTicks < BEAM_START_TICK) {
            if (isAvatar()) aimPoint = ownerLookPoint(level, GodBossConfig.BEAM_RANGE.get() * getRangeFactor());
            Player target = findTarget(level);
            if (target != null) {
                face(target.position());
                aimPoint = target.position().add(0, target.getBbHeight() * 0.5, 0);
            }
        } else if (stateTicks == BEAM_START_TICK) {
            Vec3 d = aimPoint.subtract(beamOrigin());
            beamDir = d.lengthSqr() < 1.0E-4 ? forward() : d.normalize();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 16.0F, 0.5F);
        }
        if (stateTicks >= BEAM_START_TICK && stateTicks < BEAM_END_TICK && stateTicks % 2 == 0) {
            double f = getRangeFactor() * power();
            double range = GodBossConfig.BEAM_RANGE.get() * f;
            Vec3 origin = beamOrigin();
            ErasureSkill.beam(this, level, origin, beamDir, range, GodBossConfig.BEAM_RADIUS.get() * f);
            if (stateTicks == BEAM_START_TICK) {                      // the beam itself is a 3D shock lance, not particles
                for (int i = 0; i < 6; i++) {
                    SkillFxEntity.spawn(level, SkillFxEntity.SHOCKWAVE, origin.add(beamDir.scale(range * (i + 1) / 6.5)), 1.0F, (float) (BEAM_RADIUS_FX * f), 8, 40, 14);
                }
            }
        }
        if (stateTicks >= BEAM_TICKS) enterIdle();
    }

    private static final double BEAM_RADIUS_FX = 1.6;

    private Vec3 beamOrigin() {
        Vec3 fwd = forward();
        Vec3 right = new Vec3(fwd.z, 0, -fwd.x);                      // boss's right-hand side
        return position().add(0, getBbHeight() * 0.7, 0).add(fwd.scale(getBbWidth() * 0.3)).add(right.scale(getBbWidth() * 0.3));
    }

    // ---- skill 3: ultimate - arms to the sky, rings merge, then everything in range is erased
    private void ultimateTick(ServerLevel level) {
        if (stateTicks < ULTIMATE_HIT_TICK) {
            Player target = findTarget(level);
            if (target != null) face(target.position());
            if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 20.0F, 0.5F);
        } else if (stateTicks == ULTIMATE_HIT_TICK) {
            double radius = GodBossConfig.ULTIMATE_RADIUS.get() * getRangeFactor() * power();
            Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 32.0F, 0.3F);
            ErasureSkill.sphere(this, level, c, radius);
            SkillFxEntity.spawn(level, SkillFxEntity.BIG_BANG, c, 1.0F, (float) (radius / 2.8), 25, 45, 15);
        }
        if (stateTicks >= ULTIMATE_TICKS) enterIdle();
    }

    // ---- NEW skill: celestial dragon
    private void dragonTick(ServerLevel level) {
        if (stateTicks < DRAGON_RIFT_TICK) {
            Player t = findTarget(level);
            if (t != null) face(t.position());
        }
        if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 24.0F, 0.3F);
        if (stateTicks == DRAGON_RIFT_TICK) {                                    // the dimension tears open above him
            riftPos = position().add(forward().scale(getBbHeight() * 0.6)).add(0, getBbHeight() * 1.9, 0);
            SkillFxEntity.spawn(level, SkillFxEntity.CRACK, riftPos, 0.5F, (float) (9.0 * power()), 60, 330, 30);
            level.playSound(null, riftPos.x, riftPos.y, riftPos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 64.0F, 0.3F);
        }
        if (stateTicks == DRAGON_SPAWN_TICK) CelestialDragonEntity.spawn(level, this, riftPos);
        if (stateTicks >= DRAGON_TICKS) enterIdle();
    }

    // ---- NEW skill: air punch - "infinite" damage
    private void punchTick(ServerLevel level) {
        if (stateTicks < PUNCH_HIT_TICK - 4) {
            Player t = findTarget(level);
            if (t != null) face(t.position());
        }
        if (stateTicks == PUNCH_HIT_TICK - 6) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 32.0F, 0.4F);
        if (stateTicks == PUNCH_HIT_TICK) {
            double f = getRangeFactor() * power();
            Vec3 fist = chest().add(forward().scale(getBbHeight() * 0.55));
            level.playSound(null, fist.x, fist.y, fist.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 64.0F, 0.2F);
            SkillFxEntity.spawn(level, SkillFxEntity.SHOCKWAVE, fist, 1.0F, (float) (GodBossConfig.PUNCH_RADIUS.get() * f / 2.6), 50, 70, 20);
            for (int i = 0; i < 3; i++) {                                         // the sky itself cracks
                Vec3 p = position().add((random.nextDouble() - 0.5) * 300 * f, 110 * f + random.nextDouble() * 80 * f, (random.nextDouble() - 0.5) * 300 * f);
                SkillFxEntity.spawn(level, SkillFxEntity.CRACK, p, 0.5F, (float) (8.0 * f / 1.5), 20, 100, 30);
            }
            for (int i = 0; i < 16; i++) {                                        // sky shards fall
                Vec3 p = position().add((random.nextDouble() - 0.5) * 360 * f, 200 * f + random.nextDouble() * 60 * f, (random.nextDouble() - 0.5) * 360 * f);
                SkillFxEntity.spawn(level, SkillFxEntity.SHARD, p, (float) (6 * f), (float) (8 * f), 1, 60, 10).moving(new Vec3(0, -(5.0 + random.nextDouble() * 3.0) * f, 0));
            }
            ErasureSkill.sphere(this, level, position().add(0, getBbHeight() * 0.5, 0), GodBossConfig.PUNCH_RADIUS.get() * f);
        }
        if (stateTicks >= PUNCH_TICKS) enterIdle();
    }

    // ---- NEW skill: cosmos - creates a planet, a black hole and universes and throws them at Minecraft
    private void cosmosTick(ServerLevel level) {
        double f = getRangeFactor() * power();
        double h = getBbHeight();
        Vec3 hands = chest().add(forward().scale(h * 0.3));
        if (stateTicks < 180) {
            Player t = findTarget(level);
            if (t != null) face(t.position());
        }
        if (stateTicks == 30) SkillFxEntity.spawn(level, SkillFxEntity.PLANET, hands, 0.5F, (float) (h / 6.0), 40, 150, 20);
        if (stateTicks == 90) SkillFxEntity.spawn(level, SkillFxEntity.BLACK_HOLE, hands.add(forward().scale(h * 0.05)).add(0, h * 0.08, 0), 0.5F, (float) (h / 6.0), 50, 90, 20);
        if (stateTicks == 140) {
            for (int i = 0; i < 3; i++) {
                Vec3 p = hands.add(0, h * 0.1, 0).add(new Vec3(-forward().z, 0, forward().x).scale((i - 1) * h * 0.22));
                SkillFxEntity.spawn(level, SkillFxEntity.UNIVERSE, p, 0.5F, (float) (h / 5.0), 30, 60, 15);
            }
        }
        if (stateTicks >= 180 && stateTicks < 480 && stateTicks % 8 == 0) {
            Player t = findTarget(level);
            Vec3 center = t != null ? t.position() : position();
            double r = 40 + random.nextDouble() * 180 * f;
            double a = random.nextDouble() * Math.PI * 2;
            double tx = center.x + Math.cos(a) * r, tz = center.z + Math.sin(a) * r;
            BlockPos bp = BlockPos.containing(tx, center.y, tz);
            double ty = level.hasChunkAt(bp) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, bp.getX(), bp.getZ()) : center.y;
            throwUniverse(level, hands, new Vec3(tx, ty, tz), f);
        }
        if (stateTicks == 500) {                                                  // the last, absurdly large big bang
            double radius = GodBossConfig.COSMOS_FINAL_RADIUS.get() * f;
            Vec3 c = position().add(forward().scale(radius * 0.6)).add(0, h * 0.5, 0);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 128.0F, 0.1F);
            SkillFxEntity.spawn(level, SkillFxEntity.BIG_BANG, c, 1.0F, (float) (radius / 2.8), 40, 70, 25);
            ErasureSkill.sphere(this, level, c, radius);
        }
        if (stateTicks >= COSMOS_TICKS) enterIdle();
    }

    private void throwUniverse(ServerLevel level, Vec3 from, Vec3 to, double f) {
        int flight = 22;
        int kind = switch (random.nextInt(3)) { case 0 -> SkillFxEntity.UNIVERSE; case 1 -> SkillFxEntity.PLANET; default -> SkillFxEntity.BLACK_HOLE; };
        float size = (float) (getBbHeight() / 8.0);
        SkillFxEntity.spawn(level, kind, from, size, size, 1, flight, 1).moving(to.subtract(from).scale(1.0 / flight));
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 16.0F, 0.5F);
        schedule(flight, () -> bigBang(level, to, f));
    }

    private void bigBang(ServerLevel level, Vec3 at, double f) {
        if (isRemoved()) return;
        double radius = GodBossConfig.COSMOS_IMPACT_RADIUS.get() * f;
        SkillFxEntity.spawn(level, SkillFxEntity.BIG_BANG, at, 1.0F, (float) (radius / 2.8), 14, 30, 14);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 48.0F, 0.4F);
        // real damage: everything inside is erased; the vanilla explosion does NOT break blocks (Interaction.NONE)
        ErasureSkill.sphere(this, level, at, radius);
        level.explode(this, at.x, at.y, at.z, 4.0F, Level.ExplosionInteraction.NONE);
    }

    // ---- FINAL POWER: Eternal Heaven / Universe Dissolution (the domain)
    private void domainTick(ServerLevel level) {
        double radius = GodBossConfig.DOMAIN_RADIUS.get() * getRangeFactor();
        if (stateTicks == 1) {
            domainCenter = position().add(0, getBbHeight() * 0.5, 0);
            domainCooldown = 6000;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 48.0F, 0.2F);
        }
        if (stateTicks < DOMAIN_OPEN_TICK) {
            Player t = findTarget(level);
            if (t != null) face(t.position());
        }
        if (stateTicks == DOMAIN_OPEN_TICK) {                                       // the heaven opens: a white-gold dome grows around everyone
            domainFx = SkillFxEntity.spawn(level, SkillFxEntity.DOMAIN, domainCenter, 1.0F, (float) (radius / 2.5), 90,
                    DOMAIN_CLOSE_TICK - DOMAIN_OPEN_TICK, 40);
            level.playSound(null, domainCenter.x, domainCenter.y, domainCenter.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 128.0F, 0.2F);
        }
        if (stateTicks == DOMAIN_ACTIVE_TICK) {                                     // from now on HE sets the rules
            domainActive = true;
            DomainManager.register(level, new DomainManager.Domain(getUUID(), domainCenter, radius * 0.97));
            level.playSound(null, domainCenter.x, domainCenter.y, domainCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 128.0F, 0.15F);
        }
        if (domainActive) {
            if (stateTicks % 10 == 0) stripDomainEntities(level, radius);
            if (stateTicks % 10 == 5 && beyondRulesPresent(level, radius)) { shatterDomain(level, radius); return; }
        }
        if (stateTicks == DOMAIN_DISSOLVE_TICK) {                                   // Universe Dissolution: everything under the rules is erased
            level.playSound(null, domainCenter.x, domainCenter.y, domainCenter.z, SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 128.0F, 0.2F);
            SkillFxEntity.spawn(level, SkillFxEntity.BIG_BANG, domainCenter, 1.0F, (float) (radius / 2.8), 40, 60, 25);
            ErasureSkill.sphere(this, level, domainCenter, radius);
        }
        if (stateTicks == DOMAIN_CLOSE_TICK) closeDomain();
        if (stateTicks >= DOMAIN_TICKS) enterIdle();
    }

    /** Effects, absorption and every other buff are cancelled: nothing protects anyone inside. */
    private void stripDomainEntities(ServerLevel level, double radius) {
        double r2 = radius * radius;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof net.minecraft.world.entity.LivingEntity living && com.example.godboss.DomainEvents.ruled(e)
                    && e.position().distanceToSqr(domainCenter) <= r2) {
                living.removeAllEffects();
                living.setAbsorptionAmount(0.0F);
                living.invulnerableTime = 0;
            }
        }
    }

    /** A being that is not under the rules of the domain (tag godboss:beyond_domain, optionally creative players). */
    private boolean beyondRulesPresent(ServerLevel level, double radius) {
        double r2 = radius * radius;
        boolean creative = GodBossConfig.DOMAIN_SHATTER_BY_CREATIVE.get();
        for (Entity e : level.getAllEntities()) {
            if (e.position().distanceToSqr(domainCenter) > r2) continue;
            if (e.getType().is(com.example.godboss.registry.ModEntities.BEYOND_DOMAIN)) return true;
            if (creative && e instanceof ServerPlayer p && p.isCreative() && !p.isSpectator()) return true;
        }
        return false;
    }

    /** The domain cannot be broken by force; it falls apart on its own into countless glass shards when something beyond its rules exists. */
    private void shatterDomain(ServerLevel level, double radius) {
        closeDomain();
        if (domainFx != null && !domainFx.isRemoved()) domainFx.discard();
        for (int i = 0; i < 90; i++) {
            double a = random.nextDouble() * Math.PI * 2, el = Math.asin(random.nextDouble() * 1.4 - 0.4);
            Vec3 p = domainCenter.add(Math.cos(a) * Math.cos(el) * radius * 0.96, Math.sin(el) * radius * 0.96, Math.sin(a) * Math.cos(el) * radius * 0.96);
            Vec3 inward = domainCenter.subtract(p).normalize().scale(0.6);
            SkillFxEntity.spawn(level, SkillFxEntity.GLASS, p, (float) (radius / 17.0), (float) (radius / 17.0), 1, 70 + random.nextInt(30), 12)
                    .moving(new Vec3(inward.x, -(2.5 + random.nextDouble() * 2.5), inward.z));
        }
        for (int i = 0; i < 4; i++) {
            level.playSound(null, domainCenter.x + (random.nextDouble() - 0.5) * radius, domainCenter.y, domainCenter.z + (random.nextDouble() - 0.5) * radius,
                    SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 128.0F, 0.3F + random.nextFloat() * 0.3F);
        }
        setState(DOMAIN_BREAK);
    }

    private void closeDomain() {
        if (domainActive) DomainManager.unregister(level(), getUUID());
        domainActive = false;
    }

    private void domainBreakTick(ServerLevel level) {
        if (stateTicks >= DOMAIN_BREAK_TICKS) { enterIdle(); cooldown += 120; }
    }

    // ------------------------------------------------------------------ phase machine

    /** Every lethal path ends here. Always hops to the server thread first, never throws, never removes the entity. */
    private void requestLethal() {
        MinecraftServer server = this.level().getServer();
        if (server == null) return;                                // client side: nothing to do
        if (!server.isSameThread()) { server.execute(this::requestLethal); return; }
        if (isAvatar()) return;                                    // an avatar cannot die; it is removed with /godpower or by its owner
        if (allowRemoval || isRemoved() || inCutscene()) return;   // cutscenes cannot be skipped or restarted
        if (getPhase() == 1) beginDeath();
        else if (lastStands < GodBossConfig.PHASE2_LAST_STANDS.get()) { lastStands++; beginWorldEnd(); }
        else beginFinal();
    }

    private void beginDeath() {
        scheduled.clear();
        setState(DEATH);
    }

    private void deathTick(ServerLevel level) {
        if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 16.0F, 0.4F);
        if (stateTicks == 200) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 24.0F, 0.5F);
        if (stateTicks >= DEATH_TICKS) enterPhase2();
    }

    private void enterPhase2() {
        this.entityData.set(DATA_PHASE, 2);
        bossHealth = getMaxHealth();
        super.setHealth(bossHealth);
        removeAllEffects();
        if (getAttribute(Attributes.ATTACK_DAMAGE) != null) getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5000.0);
        PehkuiCompat.setBaseScaleSmooth(this, GodBossConfig.PHASE2_SCALE.get().floatValue(), 200);
        bossEvent.setName(Component.translatable("entity.godboss.god_boss.phase2"));
        bossEvent.setColor(BossEvent.BossBarColor.WHITE);
        lastStands = 0;
        worldEndCooldown = 600;
        cooldown = 60;
        setState(TRANSFORM);
    }

    private void transformTick(ServerLevel level) {
        if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 32.0F, 0.3F);
        if (stateTicks >= TRANSFORM_TICKS) enterIdle();
    }

    public void beginWorldEnd() {
        scheduled.clear();
        worldEndCooldown = 2400;
        setState(WORLD_END);
    }

    private void worldEndTick(ServerLevel level) {
        if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 24.0F, 0.3F);
        if (stateTicks < 160) {
            Player t = findTarget(level);
            if (t != null) face(t.position());
        }
        if (stateTicks == WORLD_END_HIT_TICK) {
            Vec3 world = chest().add(forward().scale(getBbHeight() * 0.35));
            level.playSound(null, world.x, world.y, world.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 128.0F, 0.2F);
            SkillFxEntity.spawn(level, SkillFxEntity.BIG_BANG, world, 1.0F, (float) (getBbHeight() * 0.35), 30, 60, 25);
            WorldEndSkill.execute(this, level);
        }
        if (stateTicks >= WORLD_END_TICKS) enterIdle();
    }

    private void beginFinal() {
        scheduled.clear();
        setState(FINAL);
    }

    private void finalTick(ServerLevel level) {
        if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 32.0F, 0.5F);
        if (stateTicks == 120) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 32.0F, 0.2F);
        if (stateTicks == 230) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 32.0F, 0.3F);
        if (stateTicks >= FINAL_TICKS) {
            allowRemoval = true;
            remove(RemovalReason.KILLED);
        }
    }

    // ---- admin API (commands)
    // ---- Entity#setRemoved is final: EntityMixin asks these two before it runs
    @Override public boolean godboss$blocksRemoval(RemovalReason reason) { return !allowRemoval && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED); }
    @Override public void godboss$onBlockedRemoval() { requestLethal(); }

    /** The Sword of Cosmos counts as a lethal attempt even though ordinary damage never lands. */
    public void swordStrike() { requestLethal(); }

    /** Same as a lethal attempt (/kill): goes through the phases. */
    public void beginDefeat() { requestLethal(); }

    /** Skips every protection and cutscene. Use when a world is stuck. */
    public void forceRemove() {
        allowRemoval = true;
        remove(RemovalReason.DISCARDED);
    }

    /** For testing: jumps to Phase 2 without the cutscene. */
    public void debugForcePhase2() {
        if (getPhase() == 2 || level().isClientSide) return;
        scheduled.clear();
        enterPhase2();
        setState(IDLE);
    }

    /** For testing: starts one skill / cutscene directly. */
    public void debugCast(int state) {
        if (level().isClientSide || getPhase() != 2 && (state == DRAGON || state == PUNCH || state == COSMOS || state == WORLD_END || state == DOMAIN)) return;
        if (state == WORLD_END) beginWorldEnd(); else setState(state);
    }


    // ------------------------------------------------------------------ God Power avatar API
    public Optional<UUID> getOwnerUuid() { return this.entityData.get(DATA_OWNER); }

    public boolean isAvatar() { return this.entityData.get(DATA_OWNER).isPresent(); }

    public boolean isAvatarOf(Player p) {
        return p != null && this.entityData.get(DATA_OWNER).map(u -> u.equals(p.getUUID())).orElse(false);
    }

    /** Binds this boss to a player. It follows them, is aimed by their view, shows no boss bar and cannot die. */
    public void bindAvatar(ServerPlayer owner, int phase, boolean flourish) {
        this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
        scaleApplied = true;
        setAvatarForm(phase, flourish);
    }

    /** Phase 1 / Phase 2 body. With the flourish the spawn animation (descent through the sky circle) plays. */
    public void setAvatarForm(int phase, boolean flourish) {
        this.entityData.set(DATA_PHASE, Mth.clamp(phase, 1, 2));
        scheduled.clear();
        closeDomain();
        PehkuiCompat.setBaseScale(this, (phase == 2 ? GodBossConfig.PHASE2_SCALE : GodBossConfig.BOSS_SCALE).get().floatValue());
        setState(flourish ? SPAWN : IDLE);
    }

    /** Starts a skill if the avatar is free. */
    public boolean castSkill(int state) {
        if (level().isClientSide || getState() != IDLE) return false;
        if (state == WORLD_END) beginWorldEnd(); else setState(state);
        return true;
    }

    /** Keeps the avatar glued to its owner. @return false when the avatar was removed. */
    private boolean avatarFollowOwner(ServerLevel level) {
        UUID id = this.entityData.get(DATA_OWNER).orElse(null);
        Player owner = id != null ? level.getPlayerByUUID(id) : null;
        if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.isSpectator()) { forceRemove(); return false; }
        setPos(owner.getX(), owner.getY(), owner.getZ());
        setYRot(owner.getYRot());
        setYHeadRot(owner.getYRot());
        this.yBodyRot = owner.getYRot();
        return true;
    }

    private Vec3 ownerLookPoint(ServerLevel level, double range) {
        UUID id = this.entityData.get(DATA_OWNER).orElse(null);
        Player owner = id != null ? level.getPlayerByUUID(id) : null;
        return owner == null ? position().add(forward().scale(range)) : owner.getEyePosition().add(owner.getLookAngle().scale(range));
    }

    // ------------------------------------------------------------------ protection ("God-tier")

    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    @Override protected void actuallyHurt(DamageSource source, float amount) { }
    @Override public void die(DamageSource source) { if (allowRemoval) super.die(source); }

    /** Normal damage never lands; the attacker only sees a glitching INFINITY. Lethal damage types start the death flow. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || allowRemoval) return false;
        if (inCutscene()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { requestLethal(); return false; }
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        hitCounter = (hitCounter + 1) & 0xFF;
        this.entityData.set(DATA_HIT, (((attacker != null ? attacker.getId() : -1) + 1) << 8) | hitCounter);
        if (!GodBossConfig.INFINITY_MODE.get() && Float.isFinite(amount)) {
            bossHealth -= Math.max(0.0F, amount);
            if (bossHealth <= 0.0F) { bossHealth = getMaxHealth(); requestLethal(); }
        }
        return false;
    }

    /** The real HP is a private field. SynchedEntityData / attribute tampering by other mods is ignored. */
    @Override
    public float getHealth() {
        return allowRemoval || bossHealth <= 0.0F ? super.getHealth() : bossHealth;
    }

    @Override
    public void setHealth(float health) {
        if (allowRemoval) { super.setHealth(health); return; }
        float max = getMaxHealth();
        if (health <= 0.0F && !this.level().isClientSide) requestLethal();     // "HP = 0" is a lethal attempt, not a death
        bossHealth = Mth.clamp(health <= 0.0F ? max : health, 1.0F, max);
        super.setHealth(bossHealth);
    }

    /** /kill calls Entity#kill() in 1.20.1. */
    @Override public void kill() { requestLethal(); }

    /** discard() and kill() both end in remove(reason); only the final death (or chunk unload etc.) may pass. */
    @Override
    public void remove(RemovalReason reason) {
        if (!allowRemoval && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED)) {
            requestLethal();
            return;
        }
        super.remove(reason);
        if (isRemoved()) {
            bossEvent.removeAllPlayers();
            closeDomain();
        }
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() { }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean ignoreExplosion() { return true; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void checkDespawn() { }
    @Override public boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }

    // ------------------------------------------------------------------ boss bar / save data

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isAvatar()) bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        if (getPhase() == 1) bossEvent.setName(getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GodState", getState());
        tag.putInt("GodPhase", getPhase());
        tag.putInt("LastStands", lastStands);
        tag.putBoolean("ScaleApplied", scaleApplied);
        if (isAvatar()) tag.putBoolean("Avatar", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        scaleApplied = tag.getBoolean("ScaleApplied");
        discardOnLoad = tag.getBoolean("Avatar");
        lastStands = tag.getInt("LastStands");
        int phase = tag.contains("GodPhase") ? Mth.clamp(tag.getInt("GodPhase"), 1, 2) : 1;
        this.entityData.set(DATA_PHASE, phase);
        // cutscenes and skills cannot resume mid-way: a reloaded boss simply goes back to idle in its saved phase
        this.entityData.set(DATA_STATE, IDLE);
        bossHealth = getMaxHealth();
        if (phase == 2) {
            bossEvent.setName(Component.translatable("entity.godboss.god_boss.phase2"));
            bossEvent.setColor(BossEvent.BossBarColor.WHITE);
        } else if (hasCustomName()) {
            bossEvent.setName(getDisplayName());
        }
    }

    // ------------------------------------------------------------------ GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, this::animate));
    }

    private PlayState animate(AnimationState<GodBossEntity> state) {
        return state.setAndContinue(switch (getState()) {
            case SPAWN -> ANIM_SPAWN;
            case SPATIAL -> ANIM_SPATIAL;
            case BEAM -> ANIM_BEAM;
            case ULTIMATE -> ANIM_ULTIMATE;
            case DEATH -> ANIM_DEATH;
            case TRANSFORM -> ANIM_TRANSFORM;
            case WORLD_END -> ANIM_WORLD_END;
            case FINAL -> ANIM_FINAL;
            case DRAGON -> ANIM_DRAGON;
            case PUNCH -> ANIM_PUNCH;
            case COSMOS -> ANIM_COSMOS;
            case DOMAIN -> ANIM_DOMAIN;
            case DOMAIN_BREAK -> ANIM_DOMAIN_BREAK;
            default -> ANIM_IDLE;
        });
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
