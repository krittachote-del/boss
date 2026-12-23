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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * The sky around the boss, in three layers that fade into each other:
 *  - gold  (Phase 1, within 250 blocks)
 *  - space (Phase 2: black void, stars, violet haze)
 *  - white-gold heaven (inside the Eternal Heaven domain)
 * ViewportEvent.ComputeFogColor tints fog / horizon, RenderLevelStageEvent (AFTER_SKY) paints the domes over the vanilla sky.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class GoldenSkyHandler {
    private static final double FULL_RANGE = 200.0, MAX_RANGE = 250.0;
    private static final float[] GOLD = {1.0F, 0.80F, 0.16F};
    private static final float[] HORIZON = {1.0F, 0.90F, 0.45F};
    private static final int STAR_COUNT = 700;
    private static final float[][] STAR_QUADS = new float[STAR_COUNT][12];    // 4 corners x (x, y, z)

    private static float gold, prevGold, space, prevSpace;

    static {
        Random r = new Random(99);
        for (int i = 0; i < STAR_COUNT; i++) {
            double a = r.nextDouble() * Math.PI * 2, y = r.nextDouble() * 2 - 1, rad = Math.sqrt(1 - y * y);
            Vec3 d = new Vec3(Math.cos(a) * rad, y, Math.sin(a) * rad).scale(95.0);
            Vec3 ref = Math.abs(y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            double size = 0.25 + r.nextDouble() * 0.45;
            Vec3 right = d.cross(ref).normalize().scale(size), up = right.cross(d).normalize().scale(size);
            Vec3[] c = {d.add(right).add(up), d.subtract(right).add(up), d.subtract(right).subtract(up), d.add(right).subtract(up)};
            for (int k = 0; k < 4; k++) { STAR_QUADS[i][k * 3] = (float) c[k].x; STAR_QUADS[i][k * 3 + 1] = (float) c[k].y; STAR_QUADS[i][k * 3 + 2] = (float) c[k].z; }
        }
    }

    private GoldenSkyHandler() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        prevGold = gold;
        prevSpace = space;
        Minecraft mc = Minecraft.getInstance();
        float goldT = 0.0F, spaceT = 0.0F;
        if (mc.level != null && mc.player != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof GodBossEntity boss) || boss.isRemoved()) continue;
                double d = Math.sqrt(boss.distanceToSqr(mc.player));
                float f = d <= FULL_RANGE ? 1.0F : d >= MAX_RANGE ? 0.0F : (float) ((MAX_RANGE - d) / (MAX_RANGE - FULL_RANGE));
                if (boss.getPhase() == 2) {
                    spaceT = Math.max(spaceT, f);
                } else if (boss.getState() == GodBossEntity.DEATH && boss.getStateTicks() >= 200) {
                    float k = Mth.clamp((boss.getStateTicks() - 200) / 70.0F, 0.0F, 1.0F);       // after "NO!!!!" the sky turns into space
                    goldT = Math.max(goldT, f * (1 - k));
                    spaceT = Math.max(spaceT, f * k);
                } else {
                    goldT = Math.max(goldT, f);
                }
            }
        }
        gold += (goldT - gold) * 0.06F;
        space += (spaceT - space) * 0.06F;
        if (Math.abs(goldT - gold) < 0.002F) gold = goldT;
        if (Math.abs(spaceT - space) < 0.002F) space = spaceT;
    }

    private static float partial(float prev, float cur, double pt) { return Mth.lerp((float) pt, prev, cur); }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float g = partial(prevGold, gold, event.getPartialTick());
        float s = partial(prevSpace, space, event.getPartialTick());
        float dm = CutsceneClient.getDomainTint((float) event.getPartialTick());
        float r = event.getRed(), gr = event.getGreen(), b = event.getBlue();
        if (g > 0.001F) { r = Mth.lerp(g, r, GOLD[0]); gr = Mth.lerp(g, gr, GOLD[1]); b = Mth.lerp(g, b, GOLD[2]); }
        if (s > 0.001F) { r = Mth.lerp(s, r, 0.03F); gr = Mth.lerp(s, gr, 0.01F); b = Mth.lerp(s, b, 0.07F); }
        if (dm > 0.001F) { r = Mth.lerp(dm, r, 1.0F); gr = Mth.lerp(dm, gr, 0.96F); b = Mth.lerp(dm, b, 0.72F); }
        event.setRed(r); event.setGreen(gr); event.setBlue(b);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        double pt = event.getPartialTick();
        float g = partial(prevGold, gold, pt), s = partial(prevSpace, space, pt), dm = CutsceneClient.getDomainTint((float) pt);
        if (g <= 0.001F && s <= 0.001F && dm <= 0.001F) return;

        Matrix4f m = event.getPoseStack().last().pose();   // Forge 47.3.0 (1.20.1): getPoseStack() is a PoseStack, already rotated by the camera
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        if (g > 0.001F) dome(m, new float[]{GOLD[0], GOLD[1] - 0.10F, GOLD[2], 0.92F * g}, new float[]{HORIZON[0], HORIZON[1], HORIZON[2], 0.97F * g});
        if (s > 0.001F) {
            dome(m, new float[]{0.004F, 0.004F, 0.03F, s}, new float[]{0.10F, 0.03F, 0.20F, s});
            stars(m, s);
        }
        if (dm > 0.001F) dome(m, new float[]{1.0F, 0.98F, 0.80F, 0.95F * dm}, new float[]{1.0F, 0.93F, 0.60F, 0.98F * dm});

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void stars(Matrix4f m, float a) {
        long time = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < STAR_COUNT; i++) {
            float tw = 0.55F + 0.45F * (float) Math.sin(time * 0.07 + i * 1.7);
            float[] q = STAR_QUADS[i];
            for (int k = 0; k < 4; k++) b.vertex(m, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).color(0.92F, 0.94F, 1.0F, a * tw).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
    }

    /** A box around the camera: zenith colour on top, horizon colour at the equator. */
    private static void dome(Matrix4f m, float[] top, float[] hor) {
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
