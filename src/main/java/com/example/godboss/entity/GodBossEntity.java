package com.example.godboss.entity;

import com.example.godboss.compat.PehkuiCompat;
import com.example.godboss.config.GodBossConfig;
import com.example.godboss.skill.ErasureSkill;
import com.example.godboss.client.ClientHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The God-tier boss.
 *
 * State machine (synced to the client, drives the GeckoLib animation):
 * SPAWN -> IDLE -> (SPATIAL | BEAM | ULTIMATE) -> IDLE ... -> DEATH (only via /godboss defeat).
 * Animation lengths in boss.animation.json: spawn 6s, spatial 3s, beam 3.5s, ultimate 5.5s, death 5s.
 */
public class GodBossEntity extends Monster implements GeoEntity {
    public static final int SPAWN = 0, IDLE = 1, SPATIAL = 2, BEAM = 3, ULTIMATE = 4, DEATH = 5;

    public static final int SPAWN_TICKS = 120;
    public static final int SPATIAL_TICKS = 60, SPATIAL_HIT_TICK = 30;
    public static final int BEAM_TICKS = 70, BEAM_START_TICK = 20, BEAM_END_TICK = 60;
    public static final int ULTIMATE_TICKS = 110, ULTIMATE_HIT_TICK = 88;
    /** 12 s animation (240 ticks) + END??? title + TO BE CONTINUED title, then the entity is removed. */
    public static final int DEATH_TICKS = 440, DEATH_ANIM_TICKS = 240, END_TITLE_TICK = 240, CONTINUED_TITLE_TICK = 340;
    private static final int[] SPEECH_TICKS = {30, 90, 150, 210};

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.INT);

    /** (attackerId + 1) << 8 | hitCounter - changes on every hit so the attacker's client can flash "INFINITY". */
    private static final EntityDataAccessor<Integer> DATA_HIT =
            SynchedEntityData.defineId(GodBossEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_SPAWN = RawAnimation.begin().thenPlay("animation.boss.spawn");
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.boss.idle");
    private static final RawAnimation ANIM_SPATIAL = RawAnimation.begin().thenPlay("animation.boss.attack_spatial");
    private static final RawAnimation ANIM_BEAM = RawAnimation.begin().thenPlay("animation.boss.attack_beam");
    private static final RawAnimation ANIM_ULTIMATE = RawAnimation.begin().thenPlay("animation.boss.attack_ultimate");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.boss.death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.godboss.god_boss"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private int stateTicks;
    private int cooldown = 40;
    private int skillCounter;
    private int hitCounter;
    private boolean scaleApplied;
    /** True only while /godboss defeat is running; every protection below is bypassed solely for that. */
    private boolean allowRemoval;
    private Vec3 beamDir = new Vec3(0, 0, 1);
    private Vec3 aimPoint = Vec3.ZERO;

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

    // ------------------------------------------------------------------ state

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, SPAWN);
        this.entityData.define(DATA_HIT, 0);
    }

    public int getState() { return this.entityData.get(DATA_STATE); }
    public int getStateTicks() { return stateTicks; }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.stateTicks = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE.equals(key)) this.stateTicks = 0;   // client keeps its own timeline for effects
        if (DATA_HIT.equals(key) && this.level().isClientSide) {
            int attackerId = (this.entityData.get(DATA_HIT) >> 8) - 1;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onBossHit(attackerId));
        }
    }

    /** Distances in the config are for scale x10; they follow the actual Pehkui scale. */
    private double rangeFactor() {
        return PehkuiCompat.isAvailable() ? Math.max(0.1, PehkuiCompat.getBaseScale(this) / 10.0) : 1.0;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        this.stateTicks++;
        if (this.level() instanceof ServerLevel server) serverTick(server);
    }

    private void serverTick(ServerLevel level) {
        if (!scaleApplied) {
            PehkuiCompat.setBaseScale(this, GodBossConfig.BOSS_SCALE.get().floatValue());
            scaleApplied = true;
        }
        if (!allowRemoval && getHealth() < getMaxHealth()) setHealth(getMaxHealth());
        setDeltaMovement(Vec3.ZERO);                     // never pushed, knocked back or carried away
        if (tickCount % 20 == 0) removeAllEffects();     // status effects can never stick

        switch (getState()) {
            case SPAWN -> {
                if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 10.0F, 0.5F);
                if (stateTicks >= SPAWN_TICKS) enterIdle();
            }
            case IDLE -> idleTick(level);
            case SPATIAL -> spatialTick(level);
            case BEAM -> beamTick(level);
            case ULTIMATE -> ultimateTick(level);
            case DEATH -> deathTick(level);
            default -> enterIdle();
        }
        bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
    }

    private void enterIdle() {
        setState(IDLE);
        cooldown = GodBossConfig.SKILL_COOLDOWN_TICKS.get();
    }

    private Player findTarget(ServerLevel level) {
        double range = GodBossConfig.ENGAGE_RANGE.get() * rangeFactor();
        return level.getNearestPlayer(getX(), getY(), getZ(), range, e -> e instanceof Player p && p.isAlive() && !p.isSpectator());
    }

    private void face(Vec3 p) {
        float yaw = (float) (Mth.atan2(p.z - getZ(), p.x - getX()) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYHeadRot(yaw);
        this.yBodyRot = yaw;
    }

    private void idleTick(ServerLevel level) {
        Player target = findTarget(level);
        if (target != null) face(target.position());
        if (cooldown > 0) { cooldown--; return; }
        if (target == null) return;
        skillCounter++;
        if (skillCounter % 4 == 0) setState(ULTIMATE);           // every 4th skill is the ultimate
        else setState(random.nextBoolean() ? SPATIAL : BEAM);
        if (random.nextInt(3) == 0) speak(target, "godboss.taunt." + (1 + random.nextInt(6)));
    }

    // ---- skill 1: spatial rip - everything around the boss is erased
    private void spatialTick(ServerLevel level) {
        double radius = GodBossConfig.SPATIAL_RADIUS.get() * rangeFactor();
        Vec3 center = position().add(0, getBbHeight() * 0.5, 0);
        if (stateTicks == SPATIAL_HIT_TICK) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 16.0F, 0.4F);
            ErasureSkill.sphere(this, level, center, radius);
        }
        if (stateTicks >= SPATIAL_HIT_TICK && stateTicks < SPATIAL_HIT_TICK + 20) {   // expanding shock ring (visual)
            double r = radius * (stateTicks - SPATIAL_HIT_TICK + 1) / 20.0;
            for (int i = 0; i < 32; i++) {
                double a = i * (Math.PI * 2 / 32) + stateTicks * 0.1;
                ErasureSkill.sendFar(level, ParticleTypes.END_ROD, getX() + Math.cos(a) * r, center.y, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        if (stateTicks >= SPATIAL_TICKS) enterIdle();
    }

    // ---- skill 2: beam - the right arm points forward, targets on the ray are overwritten
    private void beamTick(ServerLevel level) {
        if (stateTicks < BEAM_START_TICK) {
            Player target = findTarget(level);
            if (target != null) {
                face(target.position());
                aimPoint = target.position().add(0, target.getBbHeight() * 0.5, 0);
            }
        } else if (stateTicks == BEAM_START_TICK) {
            Vec3 d = aimPoint.subtract(beamOrigin());
            beamDir = d.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 16.0F, 0.5F);
        }
        if (stateTicks >= BEAM_START_TICK && stateTicks < BEAM_END_TICK && stateTicks % 2 == 0) {
            double f = rangeFactor();
            double range = GodBossConfig.BEAM_RANGE.get() * f;
            Vec3 origin = beamOrigin();
            ErasureSkill.beam(this, level, origin, beamDir, range, GodBossConfig.BEAM_RADIUS.get() * f);
            for (double t = 0; t < range; t += 4.0 * f) {
                Vec3 p = origin.add(beamDir.scale(t));
                ErasureSkill.sendFar(level, ParticleTypes.END_ROD, p.x, p.y, p.z, 2, 0.4 * f, 0.4 * f, 0.4 * f, 0.0);
            }
        }
        if (stateTicks >= BEAM_TICKS) enterIdle();
    }

    private Vec3 beamOrigin() {
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x).scale(-1);          // boss's right-hand side
        return position().add(0, getBbHeight() * 0.7, 0).add(fwd.scale(getBbWidth() * 0.3)).add(right.scale(getBbWidth() * 0.3));
    }

    // ---- skill 3: ultimate - arms to the sky, rings merge, then everything in range is erased
    private void ultimateTick(ServerLevel level) {
        if (stateTicks < ULTIMATE_HIT_TICK) {
            Player target = findTarget(level);
            if (target != null) face(target.position());
            if (stateTicks % 4 == 0) {                              // gathering energy
                double r = 6.0 * rangeFactor() * 10.0 * (1.0 - stateTicks / (double) ULTIMATE_HIT_TICK) + 4.0;
                for (int i = 0; i < 16; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    ErasureSkill.sendFar(level, ParticleTypes.END_ROD, getX() + Math.cos(a) * r, getY() + getBbHeight() * 0.7,
                            getZ() + Math.sin(a) * r, 0, -Math.cos(a), 0.2, -Math.sin(a), 0.6);
                }
            }
            if (stateTicks == 1) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 20.0F, 0.5F);
        } else if (stateTicks == ULTIMATE_HIT_TICK) {
            double radius = GodBossConfig.ULTIMATE_RADIUS.get() * rangeFactor();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 32.0F, 0.3F);
            ErasureSkill.sendFar(level, ParticleTypes.FLASH, getX(), getY() + getBbHeight() * 0.5, getZ(), 6, 3, 3, 3, 0);
            ErasureSkill.sphere(this, level, position().add(0, getBbHeight() * 0.5, 0), radius);
        }
        if (stateTicks >= ULTIMATE_TICKS) enterIdle();
    }

    // ---- defeat (the only way the boss can be removed)
    public void beginDefeat() {
        if (getState() == DEATH) return;
        this.allowRemoval = true;
        setState(DEATH);
    }

    private void deathTick(ServerLevel level) {
        if (stateTicks == 1) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 16.0F, 0.4F);
        }
        for (int i = 0; i < SPEECH_TICKS.length; i++) {
            if (stateTicks == SPEECH_TICKS[i]) {
                broadcastSpeech(level, "godboss.speech." + (i + 1));
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 12.0F, 0.5F + i * 0.1F);
            }
        }
        // runes rising from the circle under his feet
        if (stateTicks >= 20 && stateTicks < DEATH_ANIM_TICKS && stateTicks % 3 == 0) {
            double r = 28.0 * rangeFactor();
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * r;
                ErasureSkill.sendFar(level, ParticleTypes.ENCHANT, getX() + Math.cos(a) * d, getY() + 0.5, getZ() + Math.sin(a) * d, 4, 0.3, 2.0, 0.3, 0.5);
            }
        }
        // dust: he lies on his back (behind him) between 6 s and 12 s while the model shrinks away
        if (stateTicks >= 120 && stateTicks < DEATH_ANIM_TICKS && stateTicks % 2 == 0) {
            Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-1);          // he falls toward his back
            double len = getBbHeight() * 0.9;
            for (int i = 0; i < 5; i++) {
                double t = random.nextDouble();
                double x = getX() + back.x * len * t, z = getZ() + back.z * len * t;
                ErasureSkill.sendFar(level, ParticleTypes.WHITE_ASH, x, getY() + 2.0, z, 12, 3.0 * rangeFactor() * 1.5, 1.5, 3.0 * rangeFactor() * 1.5, 0.15);
                ErasureSkill.sendFar(level, ParticleTypes.END_ROD, x, getY() + 2.0, z, 2, 2.0, 1.5, 2.0, 0.05);
            }
        }
        if (stateTicks == END_TITLE_TICK) {
            sendTitle(level, Component.literal("END???").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), null, 10, 80, 20);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 12.0F, 0.6F);
        }
        if (stateTicks == CONTINUED_TITLE_TICK) {
            sendTitle(level, Component.literal("TO BE CONTINUED").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), null, 20, 70, 30);
        }
        if (stateTicks >= DEATH_TICKS) {
            remove(RemovalReason.KILLED);
        }
    }

    private void speak(Player target, String key) {
        if (target instanceof ServerPlayer sp) sp.sendSystemMessage(speechLine(key));
    }

    private Component speechLine(String key) {
        return Component.translatable("chat.type.text",
                Component.translatable("entity.godboss.god_boss").withStyle(ChatFormatting.GOLD), Component.translatable(key));
    }

    private void broadcastSpeech(ServerLevel level, String key) {
        double r = 400.0;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < r * r) p.sendSystemMessage(speechLine(key));
        }
    }

    private void sendTitle(ServerLevel level, Component title, Component subtitle, int in, int stay, int out) {
        double r = 500.0;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) >= r * r) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
            if (subtitle != null) p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    // ------------------------------------------------------------------ protection ("God-tier")

    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    /** Nothing ever lands: no damage, no knockback, no effects. The attacker only sees a glitching "INFINITY". */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide) {
            Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
            int id = attacker != null ? attacker.getId() : -1;
            hitCounter = (hitCounter + 1) & 0xFF;
            this.entityData.set(DATA_HIT, ((id + 1) << 8) | hitCounter);
        }
        return false;
    }
    @Override protected void actuallyHurt(DamageSource source, float amount) { }
    @Override public void die(DamageSource source) { if (allowRemoval) super.die(source); }
    @Override public void setHealth(float health) { super.setHealth(allowRemoval ? health : getMaxHealth()); }

    /** /kill calls Entity#kill() in 1.20.1. */
    @Override public void kill() { }

    /** discard() and kill() both end in remove(reason); only the defeat sequence (or chunk unload etc.) may pass. */
    @Override
    public void remove(RemovalReason reason) {
        if (!allowRemoval && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED)) return;
        super.remove(reason);
        if (isRemoved()) bossEvent.removeAllPlayers();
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
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GodState", getState());
        tag.putBoolean("ScaleApplied", scaleApplied);
        tag.putBoolean("Defeating", allowRemoval);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        scaleApplied = tag.getBoolean("ScaleApplied");
        allowRemoval = tag.getBoolean("Defeating");
        if (tag.contains("GodState")) {
            this.entityData.set(DATA_STATE, tag.getInt("GodState") == DEATH ? DEATH : IDLE);
        }
        if (hasCustomName()) bossEvent.setName(getDisplayName());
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
            default -> ANIM_IDLE;
        });
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
