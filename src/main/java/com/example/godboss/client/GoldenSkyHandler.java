package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Turns the sky and fog golden while a God Boss is within 250 blocks.
 * - ViewportEvent.ComputeFogColor tints fog / horizon.
 * - RenderLevelStageEvent (AFTER_SKY) paints a gradient dome over the vanilla sky (sun, moon and stars included).
 * The intensity is eased every tick so the sky fades instead of popping.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class GoldenSkyHandler {
    private static final double FULL_RANGE = 200.0, MAX_RANGE = 250.0;
    private static final float[] GOLD = {1.0F, 0.80F, 0.16F};
    private static final float[] HORIZON = {1.0F, 0.90F, 0.45F};

    private static float intensity, prevIntensity, flash, prevFlash;

    private GoldenSkyHandler() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        prevIntensity = intensity;
        prevFlash = flash;
        Minecraft mc = Minecraft.getInstance();
        float target = 0.0F, flashTarget = 0.0F;
        if (mc.level != null && mc.player != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof GodBossEntity boss) || boss.isRemoved()) continue;
                double d = Math.sqrt(boss.distanceToSqr(mc.player));
                float t = d <= FULL_RANGE ? 1.0F : d >= MAX_RANGE ? 0.0F : (float) ((MAX_RANGE - d) / (MAX_RANGE - FULL_RANGE));
                if (boss.getState() == GodBossEntity.DEATH) {
                    t *= Mth.clamp(1.0F - (boss.getStateTicks() - GodBossEntity.DEATH_ANIM_TICKS) / 160.0F, 0.0F, 1.0F);
                }
                target = Math.max(target, t);
                if (boss.getState() == GodBossEntity.ULTIMATE) {      // white-gold flash around the strike
                    int s = boss.getStateTicks();
                    float f = s < GodBossEntity.ULTIMATE_HIT_TICK ? (s - 60) / 28.0F : 1.0F - (s - GodBossEntity.ULTIMATE_HIT_TICK) / 22.0F;
                    flashTarget = Math.max(flashTarget, Mth.clamp(f, 0.0F, 1.0F) * t);
                }
            }
        }
        intensity += (target - intensity) * 0.06F;
        if (Math.abs(target - intensity) < 0.002F) intensity = target;
        flash += (flashTarget - flash) * 0.35F;
    }

    private static float partial(float prev, float cur, double pt) { return Mth.lerp((float) pt, prev, cur); }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float i = partial(prevIntensity, intensity, event.getPartialTick());
        if (i <= 0.001F) return;
        float f = partial(prevFlash, flash, event.getPartialTick());
        event.setRed(Mth.lerp(i, event.getRed(), Mth.lerp(f, GOLD[0], 1.0F)));
        event.setGreen(Mth.lerp(i, event.getGreen(), Mth.lerp(f, GOLD[1], 0.97F)));
        event.setBlue(Mth.lerp(i, event.getBlue(), Mth.lerp(f, GOLD[2], 0.75F)));
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        float i = partial(prevIntensity, intensity, event.getPartialTick());
        if (i <= 0.001F) return;
        float f = partial(prevFlash, flash, event.getPartialTick());

        float[] top = {Mth.lerp(f, GOLD[0], 1.0F), Mth.lerp(f, GOLD[1] - 0.10F, 0.98F), Mth.lerp(f, GOLD[2], 0.80F), 0.92F * i};
        float[] hor = {Mth.lerp(f, HORIZON[0], 1.0F), Mth.lerp(f, HORIZON[1], 1.0F), Mth.lerp(f, HORIZON[2], 0.90F), 0.97F * i};

        Matrix4f m = event.getPoseStack().last().pose();   // already rotated by the camera, origin = camera
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        final float s = 100.0F;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        quad(b, m, -s, s, -s, s, s, -s, s, s, s, -s, s, s, top, top, top, top);                 // zenith
        quad(b, m, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, hor, hor, hor, hor);             // below horizon
        float[][] ring = {{-s, -s}, {s, -s}, {s, s}, {-s, s}};
        for (int k = 0; k < 4; k++) {
            float[] a = ring[k], c = ring[(k + 1) % 4];
            quad(b, m, a[0], 0, a[1], c[0], 0, c[1], c[0], s, c[1], a[0], s, a[1], hor, hor, top, top);   // upper wall
            quad(b, m, a[0], -s, a[1], c[0], -s, c[1], c[0], 0, c[1], a[0], 0, a[1], hor, hor, hor, hor); // lower wall
        }
        BufferUploader.drawWithShader(b.end());

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void quad(BufferBuilder b, Matrix4f m,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float[] c1, float[] c2, float[] c3, float[] c4) {
        b.vertex(m, x1, y1, z1).color(c1[0], c1[1], c1[2], c1[3]).endVertex();
        b.vertex(m, x2, y2, z2).color(c2[0], c2[1], c2[2], c2[3]).endVertex();
        b.vertex(m, x3, y3, z3).color(c3[0], c3[1], c3[2], c3[3]).endVertex();
        b.vertex(m, x4, y4, z4).color(c4[0], c4[1], c4[2], c4[3]).endVertex();
    }
}
