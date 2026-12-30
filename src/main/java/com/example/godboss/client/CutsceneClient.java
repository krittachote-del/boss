package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.CelestialDragonEntity;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.entity.SkillFxEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

/**
 * Scripted cutscenes. The server only changes the boss's synced state; every client derives the camera, shake, letterbox
 * and text from (state, ticks-in-state), so nothing extra has to be sent over the network.
 * The camera is a client-only dummy entity that is never added to the level.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class CutsceneClient {
    private static final double SEARCH_RANGE = 450.0;
    /**
     * Overlays are compared by id. VanillaGuiOverlay#type() is still null while this class is being loaded
     * (Forge registers the overlays later), and Set.of(null) crashed the whole mod at startup.
     */
    private static final Set<ResourceLocation> HIDDEN_IN_CUTSCENE = Set.of(
            VanillaGuiOverlay.HOTBAR.id(), VanillaGuiOverlay.CROSSHAIR.id(), VanillaGuiOverlay.PLAYER_HEALTH.id(),
            VanillaGuiOverlay.ARMOR_LEVEL.id(), VanillaGuiOverlay.FOOD_LEVEL.id(), VanillaGuiOverlay.AIR_LEVEL.id(),
            VanillaGuiOverlay.MOUNT_HEALTH.id(), VanillaGuiOverlay.EXPERIENCE_BAR.id(), VanillaGuiOverlay.JUMP_BAR.id(),
            VanillaGuiOverlay.ITEM_NAME.id(), VanillaGuiOverlay.POTION_ICONS.id());
    /** Inside the Eternal Heaven domain every "system" is gone: health, armour, food, XP, items... */
    private static final Set<ResourceLocation> HIDDEN_IN_DOMAIN = HIDDEN_IN_CUTSCENE;

    private static GodBossEntity active;
    private static GodBossEntity overlayBoss;
    private static ArmorStand camera;
    private static boolean engaged;
    private static float shake, prevShake, flash, prevFlash, domainTint, prevDomainTint;
    private static boolean inDomain;

    private CutsceneClient() {}

    // ------------------------------------------------------------------ accessors for the overlay / sky
    public static boolean isEngaged() { return engaged && active != null; }
    public static GodBossEntity getActive() { return active; }
    /** Nearest boss in any cutscene state (the overlay keeps drawing after the camera is released). */
    public static GodBossEntity getOverlayBoss() { return overlayBoss; }
    public static boolean isInDomain() { return inDomain; }
    public static float getFlash(float pt) { return Mth.lerp(pt, prevFlash, flash); }
    public static float getDomainTint(float pt) { return Mth.lerp(pt, prevDomainTint, domainTint); }
    public static float getShake(float pt) { return Mth.lerp(pt, prevShake, shake); }

    // ------------------------------------------------------------------ per-tick logic
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        prevShake = shake; prevFlash = flash; prevDomainTint = domainTint;
        if (mc.level == null || mc.player == null) { release(mc); overlayBoss = null; shake = flash = domainTint = 0; inDomain = false; return; }

        GodBossEntity boss = null, ovl = null;
        double best = SEARCH_RANGE * SEARCH_RANGE, bestOvl = SEARCH_RANGE * SEARCH_RANGE;
        float targetShake = 0, targetFlash = 0;
        boolean domainNow = false;
        float domainStrength = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof GodBossEntity b && !b.isRemoved() && b.inCutscene()) {
                double d = b.distanceToSqr(mc.player);
                if (d < bestOvl) { bestOvl = d; ovl = b; }
                // the owner of an avatar keeps full control: no camera takeover for their own skills
                if (d < best && !b.isAvatarOf(mc.player) && !(b.getState() == GodBossEntity.FINAL && b.getStateTicks() >= 395)) { best = d; boss = b; }
            } else if (e instanceof SkillFxEntity fx && !fx.isRemoved()) {
                if (fx.getKind() == SkillFxEntity.BIG_BANG && fx.getAgeTicks() < 10 && fx.distanceToSqr(mc.player) < 500 * 500) {
                    targetShake = Math.max(targetShake, 0.8F * (1.0F - fx.getAgeTicks() / 10.0F));
                }
                if (fx.getKind() == SkillFxEntity.DOMAIN) {
                    double inner = fx.getFxScale() * 2.5 * 0.97;
                    if (fx.getFxScale() > 5 && fx.distanceToSqr(mc.player) < inner * inner) {
                        domainNow = true;
                        domainStrength = Math.max(domainStrength, Mth.clamp(fx.getFxScale() / 60.0F, 0.0F, 1.0F));
                    }
                }
            }
        }
        overlayBoss = ovl;
        inDomain = domainNow && !ClientGodState.isEnabled();      // God Power holders are not under the domain's rules
        domainTint += ((domainNow ? domainStrength : 0.0F) - domainTint) * 0.08F;

        if (boss != null) {
            active = boss;
            float t = boss.getStateTicks();
            targetShake = Math.max(targetShake, shakeFor(boss.getState(), t));
            targetFlash = flashFor(boss.getState(), t);
            engage(mc);
        } else {
            release(mc);
        }
        shake += (targetShake - shake) * 0.5F;
        flash += (targetFlash - flash) * 0.6F;
    }

    private static void engage(Minecraft mc) {
        if (camera == null || camera.level() != mc.level) camera = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        if (!engaged) {
            engaged = true;
            camera.setPos(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ());
        }
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    private static void release(Minecraft mc) {
        if (engaged && mc.player != null && mc.getCameraEntity() == camera) mc.setCameraEntity(mc.player);
        engaged = false;
        active = null;
    }

    /** Called once per rendered frame: moves the dummy camera along the scripted path. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !engaged || active == null || camera == null) return;
        if (active.isRemoved()) return;
        float t = active.getStateTicks() + event.renderTickTime;
        double[] c = cameraFor(active, t);
        camera.setPos(c[0], c[1] - camera.getEyeHeight(), c[2]);
        camera.xo = camera.xOld = c[0]; camera.yo = camera.yOld = c[1] - camera.getEyeHeight(); camera.zo = camera.zOld = c[2];
        camera.setYRot((float) c[3]); camera.setXRot((float) c[4]);
        camera.yRotO = (float) c[3]; camera.xRotO = (float) c[4];
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float s = Mth.lerp((float) event.getPartialTick(), prevShake, shake);
        if (s <= 0.01F) return;
        long ms = System.nanoTime() / 1_000_000L;
        event.setYaw(event.getYaw() + (float) (Math.sin(ms * 0.043) + Math.sin(ms * 0.117)) * 1.6F * s);
        event.setPitch(event.getPitch() + (float) (Math.sin(ms * 0.051 + 1) + Math.sin(ms * 0.131)) * 1.6F * s);
        event.setRoll(event.getRoll() + (float) Math.sin(ms * 0.07) * 5.0F * s);
    }

    @SubscribeEvent
    public static void onMovement(MovementInputUpdateEvent event) {
        if (!engaged) return;
        var in = event.getInput();
        in.forwardImpulse = 0; in.leftImpulse = 0; in.jumping = false; in.shiftKeyDown = false;
        in.up = false; in.down = false; in.left = false; in.right = false;
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (engaged || inDomain) event.setCanceled(true);           // no attacking / using items in a cutscene or inside the domain
    }

    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (engaged && HIDDEN_IN_CUTSCENE.contains(event.getOverlay().id())) event.setCanceled(true);
        else if (inDomain && HIDDEN_IN_DOMAIN.contains(event.getOverlay().id())) event.setCanceled(true);
    }

    // ------------------------------------------------------------------ the scripts
    private static float smooth(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * Mth.clamp(t, 0, 1); }

    private static float shakeFor(int state, float t) {
        return switch (state) {
            case GodBossEntity.DEATH -> t < 200 ? 0.05F : lerp(0.2F, 1.0F, (t - 200) / 70F);
            case GodBossEntity.TRANSFORM -> lerp(1.0F, 0.2F, t / 240F);
            case GodBossEntity.WORLD_END -> t < 160 ? 0.1F : t < 205 ? lerp(0.2F, 1.0F, (t - 160) / 45F) : lerp(1.0F, 0.0F, (t - 205) / 40F);
            case GodBossEntity.FINAL -> t < 50 ? 0.4F : t < 120 ? 0.9F : t < 330 ? 0.3F : 0.1F;
            case GodBossEntity.DRAGON -> t < 20 ? 0.0F : t < 90 ? lerp(0.0F, 0.6F, (t - 20) / 70F) : 0.12F;
            case GodBossEntity.PUNCH -> t < 36 ? 0.1F : t < 60 ? 1.0F : lerp(1.0F, 0.2F, (t - 60) / 80F);
            case GodBossEntity.COSMOS -> 0.18F;
            case GodBossEntity.DOMAIN -> t < 40 ? 0.1F : t < 140 ? lerp(0.3F, 0.9F, (t - 40) / 100F) : t > 620 ? 0.8F : 0.08F;
            case GodBossEntity.DOMAIN_BREAK -> lerp(1.0F, 0.2F, t / 100F);
            default -> 0.0F;
        };
    }

    private static float flashFor(int state, float t) {
        return switch (state) {
            case GodBossEntity.WORLD_END -> t >= 200 && t < 230 ? 1.0F - (t - 200) / 30F : 0.0F;
            case GodBossEntity.DOMAIN -> t >= 120 && t < 160 ? 1.0F - Math.abs(t - 135) / 25F : t >= 620 && t < 650 ? 1.0F - (t - 620) / 30F : 0.0F;
            case GodBossEntity.PUNCH -> t >= 40 && t < 52 ? 1.0F - (t - 40) / 12F : 0.0F;
            case GodBossEntity.COSMOS -> t >= 500 && t < 540 ? 1.0F - (t - 500) / 40F : 0.0F;
            case GodBossEntity.TRANSFORM -> t < 20 ? 1.0F - t / 20F : 0.0F;
            default -> 0.0F;
        };
    }

    private static CelestialDragonEntity findDragon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof CelestialDragonEntity d && !d.isRemoved()) return d;
        return null;
    }

    /** @return {x, y(eye), z, yaw, pitch} */
    private static double[] cameraFor(GodBossEntity boss, float t) {
        double h = boss.getBbHeight();
        Vec3 base = boss.position();
        Vec3 fwd = Vec3.directionFromRotation(0, boss.getYRot());
        float d, hh, tt, orbit = 0, fwdOff = 0;
        Vec3 aim = null;
        switch (boss.getState()) {
            case GodBossEntity.DEATH -> { float s = smooth(t / 200F); d = lerp(1.15F, 0.65F, s); hh = lerp(0.4F, 0.2F, s); tt = lerp(0.6F, 0.2F, s); orbit = lerp(-15, 30, t / 270F); }
            case GodBossEntity.TRANSFORM -> { d = 1.5F; hh = lerp(0.1F, 0.35F, t / 240F); tt = 0.75F; orbit = lerp(30, 70, t / 240F); }
            case GodBossEntity.WORLD_END -> {
                if (t < 40) { d = lerp(1.3F, 1.0F, t / 40F); hh = 0.5F; tt = 0.55F; }
                else if (t < 160) { float s = smooth((t - 40) / 120F); d = lerp(1.0F, 0.38F, s); hh = lerp(0.5F, 0.58F, s); tt = 0.58F; fwdOff = 0.2F * s; }
                else if (t < 200) { d = lerp(0.38F, 0.30F, (t - 160) / 40F); hh = 0.58F; tt = 0.58F; fwdOff = 0.2F; }
                else { float s = smooth((t - 200) / 80F); d = lerp(0.30F, 1.4F, s); hh = lerp(0.55F, 0.35F, s); tt = lerp(0.58F, 0.5F, s); fwdOff = lerp(0.2F, 0F, s); }
            }
            case GodBossEntity.FINAL -> { d = 0.9F; hh = 0.4F; tt = 0.55F; orbit = lerp(0, 20, Math.min(t, 120) / 120F); }
            case GodBossEntity.DRAGON -> {
                if (t < 20) { d = lerp(1.2F, 1.0F, t / 20F); hh = 0.5F; tt = 0.6F; }
                else if (t < 90) { float s = smooth((t - 20) / 70F); d = lerp(1.0F, 0.7F, s); hh = lerp(0.5F, 0.9F, s); tt = lerp(0.6F, 1.9F, s); }
                else {
                    d = 1.9F; hh = 0.7F; tt = 0.6F; orbit = lerp(0, 50, (t - 90) / 310F);
                    CelestialDragonEntity dragon = findDragon();
                    if (dragon != null) aim = base.add(0, h * 0.6, 0).lerp(dragon.position(), 0.55);
                }
            }
            case GodBossEntity.PUNCH -> {
                if (t < 36) { d = lerp(0.9F, 0.55F, smooth(t / 36F)); hh = 0.5F; tt = 0.55F; orbit = lerp(50, 35, t / 36F); }
                else if (t < 46) { d = 0.5F; hh = 0.5F; tt = 0.55F; orbit = 35; }
                else { float s = smooth((t - 46) / 94F); d = lerp(0.5F, 1.9F, s); hh = 0.5F; tt = lerp(0.55F, 0.9F, s); orbit = lerp(35, 0, s); }
            }
            case GodBossEntity.COSMOS -> {
                if (t < 180) { d = lerp(0.9F, 0.45F, smooth(t / 60F)); hh = 0.55F; tt = 0.6F; fwdOff = 0.2F; }
                else if (t < 480) { d = 2.2F; hh = 0.4F; tt = 0.45F; orbit = (t - 180) * 1.2F; }
                else { float s = smooth((t - 480) / 80F); d = lerp(2.2F, 3.6F, s); hh = lerp(0.4F, 0.9F, s); tt = 0.5F; orbit = 360 + (t - 480) * 0.6F; }
            }
            case GodBossEntity.DOMAIN -> {
                if (t < 40) { d = lerp(0.8F, 0.9F, t / 40F); hh = 0.5F; tt = 0.62F; }
                else if (t < 140) { float s = smooth((t - 40) / 100F); d = lerp(0.9F, 2.6F, s); hh = lerp(0.5F, 1.1F, s); tt = 0.6F; }
                else if (t < 620) { d = 2.6F; hh = lerp(1.1F, 0.8F, (t - 140) / 480F); tt = 0.6F; orbit = (t - 140) * 0.4F; }
                else { float s = smooth((t - 620) / 100F); d = lerp(2.6F, 1.2F, s); hh = lerp(0.8F, 0.4F, s); tt = 0.6F; orbit = 192 + (t - 620) * 0.4F; }
            }
            case GodBossEntity.DOMAIN_BREAK -> { d = 2.2F; hh = 0.7F; tt = 0.6F; orbit = t * 0.8F; }
            default -> { d = 1.5F; hh = 0.5F; tt = 0.5F; }
        }
        Vec3 around = fwd.yRot((float) Math.toRadians(-orbit));
        Vec3 pos = base.add(around.scale(d * h)).add(0, hh * h, 0);
        Vec3 target = aim != null ? aim : base.add(fwd.scale(fwdOff * h)).add(0, tt * h, 0);
        Vec3 look = target.subtract(pos);
        double yaw = Math.toDegrees(Mth.atan2(look.z, look.x)) - 90.0;
        double pitch = -Math.toDegrees(Mth.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)));
        return new double[]{pos.x, pos.y, pos.z, yaw, pitch};
    }
}
