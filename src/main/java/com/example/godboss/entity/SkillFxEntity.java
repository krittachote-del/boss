package com.example.godboss.entity;

import com.example.godboss.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A purely visual 3D effect (dimensional crack, shock wave, sky shard, black hole, universe, big bang, planet).
 * It has no health, collision or AI: the boss scripts its position, size and lifetime from the server,
 * and it is never saved to disk (EntityType.noSave).
 */
public class SkillFxEntity extends Entity implements GeoEntity {
    public static final int CRACK = 0, SHOCKWAVE = 1, SHARD = 2, BLACK_HOLE = 3, UNIVERSE = 4, BIG_BANG = 5, PLANET = 6, DOMAIN = 7, GLASS = 8;
    /** Matches the model / animation names written by tools/generate_fx.py. */
    public static final String[] NAMES = {"crack", "shockwave", "shard", "blackhole", "universe", "bigbang", "planet", "domain", "glass"};

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(SkillFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(SkillFxEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // server-side script
    private int age, life = 100, growTicks = 1, fadeTicks = 10;
    private float targetScale = 1.0F, startScale = 0.01F;
    private Vec3 velocity = Vec3.ZERO;

    public SkillFxEntity(EntityType<? extends SkillFxEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    /** Spawns an effect. Scale is the final render scale in blocks per model block; it eases in over growTicks and out over fadeTicks. */
    public static SkillFxEntity spawn(ServerLevel level, int kind, Vec3 pos, float startScale, float targetScale, int growTicks, int life, int fadeTicks) {
        SkillFxEntity e = new SkillFxEntity(ModEntities.SKILL_FX.get(), level);
        e.setPos(pos.x, pos.y, pos.z);
        e.entityData.set(DATA_KIND, kind);
        e.startScale = startScale;
        e.targetScale = targetScale;
        e.growTicks = Math.max(1, growTicks);
        e.life = life;
        e.fadeTicks = Math.max(1, fadeTicks);
        e.entityData.set(DATA_SCALE, startScale);
        level.addFreshEntity(e);
        return e;
    }

    public SkillFxEntity moving(Vec3 perTick) { this.velocity = perTick; return this; }

    public int getKind() { return Mth.clamp(this.entityData.get(DATA_KIND), 0, NAMES.length - 1); }
    public int getAgeTicks() { return age; }
    public float getFxScale() { return this.entityData.get(DATA_SCALE); }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, CRACK);
        this.entityData.define(DATA_SCALE, 0.01F);
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (this.level().isClientSide) return;
        if (!velocity.equals(Vec3.ZERO)) setPos(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
        float grow = Mth.clamp(age / (float) growTicks, 0.0F, 1.0F);
        grow = grow * grow * (3 - 2 * grow);                                       // smoothstep
        float fade = Mth.clamp((life - age) / (float) fadeTicks, 0.0F, 1.0F);
        float s = Mth.lerp(grow, startScale, targetScale) * fade;
        if (Math.abs(s - this.entityData.get(DATA_SCALE)) > 1.0E-3F) this.entityData.set(DATA_SCALE, Math.max(s, 0.001F));
        if (age >= life) discard();
    }

    // ---- no interaction, no saving, no damage
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return true; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }

    // ---- GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            String name = "fx." + NAMES[getKind()];
            return state.setAndContinue(getKind() == CRACK ? RawAnimation.begin().thenPlayAndHold(name) : RawAnimation.begin().thenLoop(name));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
