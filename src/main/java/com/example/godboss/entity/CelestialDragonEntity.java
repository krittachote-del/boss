package com.example.godboss.entity;

import com.example.godboss.config.GodBossConfig;
import com.example.godboss.registry.ModEntities;
import com.example.godboss.skill.ErasureSkill;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * The celestial dragon: a long white serpent with golden magic circles at its neck and claws.
 * It is not a living entity, so it has no health bar, no damage handling and nothing can hurt or remove it:
 * only its own script ends it. Everything its body touches is erased (capsule maths, no hitbox).
 *
 * Script (age in ticks): 0-40 emerges from the rift, 40-160 circles the boss, 160-200 dives at a player,
 * 200-240 keeps flying straight through, 240-300 climbs away and shrinks.
 */
public class CelestialDragonEntity extends Entity implements GeoEntity, com.example.godboss.api.IRemovalGuard {
    public static final int LIFE = 300;
    private static final EntityDataAccessor<Float> DATA_GROW = SynchedEntityData.defineId(CelestialDragonEntity.class, EntityDataSerializers.FLOAT);
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("dragon.fly");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Deque<Vec3> trail = new ArrayDeque<>();
    private UUID ownerId;
    private Vec3 orbitCenter = Vec3.ZERO, start = Vec3.ZERO, diveFrom = Vec3.ZERO, diveTo = Vec3.ZERO, exitDir = new Vec3(0, 0.4, 1);
    private double orbitRadius = 150, orbitStartAngle;
    private double f = 1.5;
    private int age;
    private boolean allowRemoval;

    public CelestialDragonEntity(EntityType<? extends CelestialDragonEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    public static CelestialDragonEntity spawn(ServerLevel level, GodBossEntity owner, Vec3 riftPos) {
        CelestialDragonEntity d = new CelestialDragonEntity(ModEntities.CELESTIAL_DRAGON.get(), level);
        d.ownerId = owner.getUUID();
        d.f = owner.getRangeFactor();
        d.start = riftPos;
        d.orbitCenter = owner.position().add(0, owner.getBbHeight() * 1.5, 0);
        d.orbitRadius = 130.0 * d.f;
        d.orbitStartAngle = Math.atan2(riftPos.z - owner.getZ(), riftPos.x - owner.getX());
        d.setPos(riftPos.x, riftPos.y, riftPos.z);
        level.addFreshEntity(d);
        level.playSound(null, riftPos.x, riftPos.y, riftPos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 64.0F, 0.4F);
        return d;
    }

    @Override public boolean godboss$blocksRemoval(RemovalReason reason) { return !allowRemoval && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED); }
    @Override public void godboss$onBlockedRemoval() { }

    /** Nothing can erase the dragon except the Sword of Cosmos. */
    public void eraseBySword() { allowRemoval = true; discard(); }

    public float getGrow() { return this.entityData.get(DATA_GROW); }

    @Override
    protected void defineSynchedData() { this.entityData.define(DATA_GROW, 0.05F); }

    // ------------------------------------------------------------------ server script
    @Override
    public void tick() {
        super.tick();
        age++;
        if (!(this.level() instanceof ServerLevel level)) return;
        GodBossEntity owner = ownerId != null && level.getEntity(ownerId) instanceof GodBossEntity b ? b : null;
        if (age >= LIFE || owner == null || owner.isRemoved()) { allowRemoval = true; discard(); return; }

        Vec3 prev = position();
        Vec3 next = pathPoint(level, owner);
        setPos(next.x, next.y, next.z);
        Vec3 d = next.subtract(prev);
        if (d.lengthSqr() > 1.0E-4) {
            float yaw = (float) (Mth.atan2(d.z, d.x) * (180.0 / Math.PI)) - 90.0F;
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            setYRot(yaw);
            setXRot(Mth.clamp(pitch, -85.0F, 85.0F));
        }
        float grow = age < 40 ? Mth.lerp(age / 40.0F, 0.05F, 1.0F) : age > 250 ? Mth.lerp((age - 250) / 50.0F, 1.0F, 0.15F) : 1.0F;
        this.entityData.set(DATA_GROW, grow);

        trail.addFirst(next);
        while (trail.size() > 26) trail.removeLast();
        if (age % 2 == 0 && trail.size() > 2) {
            List<Vec3> pts = new ArrayList<>(trail);
            ErasureSkill.polyline(owner, level, pts, GodBossConfig.DRAGON_RADIUS.get() * f * grow);
        }
        if (age == 160) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 64.0F, 0.6F);
    }

    private Vec3 pathPoint(ServerLevel level, GodBossEntity owner) {
        if (age <= 40) {                                                    // emerge from the rift toward the orbit start
            double t = age / 40.0;
            Vec3 orbitStart = orbitPoint(0);
            return start.lerp(orbitStart, t * t * (3 - 2 * t));
        }
        if (age <= 160) return orbitPoint(age - 40);                        // one full lap around the boss
        if (age == 161) {                                                   // lock the dive
            Player target = level.getNearestPlayer(getX(), getY(), getZ(), 600.0 * f, e -> e instanceof Player p && p.isAlive() && !p.isSpectator() && !com.example.godboss.power.GodPower.has(p));
            diveFrom = position();
            diveTo = target != null ? target.position() : owner.position().add(Vec3.directionFromRotation(0, owner.getYRot()).scale(120.0 * f));
            exitDir = diveTo.subtract(diveFrom).normalize();
        }
        if (age <= 200) {                                                   // dive
            double t = (age - 160) / 40.0;
            return diveFrom.lerp(diveTo, t * t);
        }
        if (age <= 240) return position().add(exitDir.scale(diveTo.distanceTo(diveFrom) / 40.0 * 1.6)); // keep going straight
        return position().add(exitDir.x * 3.0 * f, 6.0 * f, exitDir.z * 3.0 * f);                       // climb away
    }

    private Vec3 orbitPoint(int tick) {
        double a = orbitStartAngle + tick * (Math.PI * 2 / 120.0);
        return new Vec3(orbitCenter.x + Math.cos(a) * orbitRadius, orbitCenter.y + Math.sin(tick * 0.09) * 18.0 * f, orbitCenter.z + Math.sin(a) * orbitRadius);
    }

    // ------------------------------------------------------------------ nothing can touch it
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return true; }
    @Override public void kill() { }
    @Override public boolean canChangeDimensions() { return false; }

    @Override
    public void remove(RemovalReason reason) {
        if (!allowRemoval && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED)) return;
        super.remove(reason);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> state.setAndContinue(FLY)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
