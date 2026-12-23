package com.example.godboss.client;

import com.example.godboss.entity.GodBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.Random;

/** Letterbox, flashes, the on-screen words of every cutscene, the Eternal Heaven tint, and the "outer god" space scene. */
public final class CutsceneOverlay {
    private record Line(int state, int from, int to, String text, float scale, int rgb, float corrupt, float jitter, float yPct, boolean split) {}

    private static final String INF = "\u221E";
    private static final Line[] LINES = {
            // phase-1 death
            new Line(GodBossEntity.DEATH, 100, 185, "IS DEATH??", 5.0F, 0xFFFFFF, 0.04F, 4, 0.42F, true),
            new Line(GodBossEntity.DEATH, 200, 270, "NO!!!!", 8.0F, 0xFF2020, 0.18F, 22, 0.42F, true),
            // the world is end
            new Line(GodBossEntity.WORLD_END, 40, 150, "THE WORLD IS END", 4.5F, 0xFFFFFF, 0.05F, 6, 0.40F, true),
            // final death
            new Line(GodBossEntity.FINAL, 0, 50, "OH NO", 6.0F, 0xFFFFFF, 0.03F, 6, 0.42F, true),
            new Line(GodBossEntity.FINAL, 50, 120, "THE END IS COMING", 4.5F, 0xFF2020, 0.10F, 14, 0.42F, true),
            new Line(GodBossEntity.FINAL, 330, 365, "TO BE CONTINUE", 3.5F, 0xFFD54A, 0.0F, 2, 0.82F, false),
            new Line(GodBossEntity.FINAL, 365, 395, "TO BE CONTINUE", 3.5F, 0xFF4040, 0.45F, 12, 0.82F, true),
            new Line(GodBossEntity.FINAL, 395, 430, "TO BE END", 3.5F, 0xFF2020, 0.05F, 10, 0.82F, true),
            // dragon
            new Line(GodBossEntity.DRAGON, 25, 85, "SPACE-TIME FRACTURE", 3.5F, 0xE0E0FF, 0.08F, 8, 0.80F, true),
            new Line(GodBossEntity.DRAGON, 95, 170, "CELESTIAL DRAGON", 4.0F, 0xFFE080, 0.02F, 3, 0.80F, false),
            // air punch
            new Line(GodBossEntity.PUNCH, 40, 125, "INFINITE DAMAGE", 5.0F, 0xFFFFFF, 0.08F, 12, 0.40F, true),
            new Line(GodBossEntity.PUNCH, 44, 125, "DAMAGE = " + INF, 2.2F, 0xFF4060, 0.1F, 6, 0.55F, true),
            // cosmos
            new Line(GodBossEntity.COSMOS, 30, 110, "GENESIS", 4.5F, 0xFFFFFF, 0.02F, 3, 0.80F, false),
            new Line(GodBossEntity.COSMOS, 190, 280, "UNIVERSES: " + INF, 4.0F, 0xB0A0FF, 0.05F, 6, 0.80F, true),
            new Line(GodBossEntity.COSMOS, 500, 570, "BIG BANG \u00D7 " + INF, 4.5F, 0xFFFFFF, 0.06F, 10, 0.42F, true),
            // eternal heaven
            new Line(GodBossEntity.DOMAIN, 40, 150, "ETERNAL HEAVEN", 4.5F, 0xFFF4C0, 0.03F, 3, 0.36F, false),
            new Line(GodBossEntity.DOMAIN, 70, 180, "สวรรค์นิรันดร์กาล", 3.0F, 0xFFE080, 0.0F, 1, 0.50F, false),
            new Line(GodBossEntity.DOMAIN, 140, 215, "ALL SYSTEMS ARE VOID", 2.4F, 0xFFFFFF, 0.1F, 6, 0.70F, true),
            new Line(GodBossEntity.DOMAIN, 230, 330, "UNIVERSE DISSOLUTION", 4.5F, 0xFFF4C0, 0.03F, 3, 0.36F, false),
            new Line(GodBossEntity.DOMAIN, 250, 340, "จักรวาลสูญสลาย", 3.0F, 0xFFE080, 0.0F, 1, 0.50F, false),
            new Line(GodBossEntity.DOMAIN, 620, 700, "END OF ALL RULES", 4.0F, 0xFFFFFF, 0.1F, 8, 0.42F, true),
            new Line(GodBossEntity.DOMAIN_BREAK, 0, 90, "THE DOMAIN SHATTERS", 4.0F, 0xFFFFFF, 0.1F, 10, 0.40F, true),
    };

    // star field for the space scene: x, y in [-1, 1], z0 in [0, 1)
    private static final float[][] STARS = new float[320][3];
    static {
        Random r = new Random(1234);
        for (float[] s : STARS) { s[0] = r.nextFloat() * 2 - 1; s[1] = r.nextFloat() * 2 - 1; s[2] = r.nextFloat(); }
    }

    private CutsceneOverlay() {}

    private static float smooth(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    public static final IGuiOverlay OVERLAY = (gui, g, pt, w, h) -> {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        GodBossEntity boss = CutsceneClient.getOverlayBoss();

        // Eternal Heaven: the whole screen turns white-yellow
        float tint = CutsceneClient.getDomainTint(pt);
        if (tint > 0.01F) g.fill(0, 0, w, h, ((int) (tint * 70) << 24) | 0xFFF2A8);

        if (boss == null) return;
        int state = boss.getState();
        float t = boss.getStateTicks() + pt;

        boolean space = state == GodBossEntity.FINAL && t >= 120 && t < 430;
        if (space) drawSpace(g, w, h, t - 120);

        float flash = CutsceneClient.getFlash(pt);
        if (flash > 0.01F) {
            boolean gold = state == GodBossEntity.DOMAIN || state == GodBossEntity.TRANSFORM;
            g.fill(0, 0, w, h, ((int) (Mth.clamp(flash, 0, 1) * 255) << 24) | (gold ? 0xFFF2B0 : 0xFFFFFF));
        }

        for (Line l : LINES) {
            if (l.state() != state || t < l.from() || t >= l.to()) continue;
            float a = Math.min(1.0F, Math.min((t - l.from()) / 8.0F, (l.to() - t) / 8.0F));
            GlitchText.draw(g, font, l.text(), w / 2.0F, h * l.yPct(), l.scale(), l.rgb(), (int) (255 * a), l.corrupt(), l.jitter(), l.split());
        }

        if (CutsceneClient.isEngaged() && !space) {                                  // cinematic bars
            int bar = (int) (h * 0.11F * smooth(t / 20.0F));
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    };

    /** The outer-god scene: warp through the stars, then a vast eye opens in the dark. u = ticks since the scene began. */
    private static void drawSpace(GuiGraphics g, int w, int h, float u) {
        float fade = Mth.clamp(u / 25.0F, 0, 1);
        g.fill(0, 0, w, h, ((int) (fade * 255) << 24) | 0x000004);
        g.fillGradient(0, 0, w, h / 2, ((int) (fade * 70) << 24) | 0x3A1070, 0x00000000);
        g.fillGradient(0, h / 2, w, h, 0x00000000, ((int) (fade * 60) << 24) | 0x601020);

        float travel = 0.012F * Math.min(u, 100) + 0.0009F * Math.max(0, u - 100);
        float cx = w / 2.0F, cy = h / 2.0F, scale = w * 0.07F;
        for (float[] s : STARS) {
            float z = s[2] - travel;
            z -= (float) Math.floor(z);
            if (z < 0.03F) continue;
            int x = (int) (cx + s[0] / z * scale), y = (int) (cy + s[1] / z * scale);
            if (x < 0 || y < 0 || x >= w || y >= h) continue;
            int size = 1 + (int) ((1 - z) * 3);
            int a = (int) (fade * 255 * (1 - z * 0.6F));
            g.fill(x, y, x + size, y + size, (Math.max(a, 8) << 24) | 0xE8E8FF);
        }
        if (u > 95) drawEye(g, w, h, u - 95);
        g.fillGradient(0, 0, w, h / 5, 0xFF000000, 0x00000000);
        g.fillGradient(0, h - h / 5, w, h, 0x00000000, 0xFF000000);
    }

    private static void drawEye(GuiGraphics g, int w, int h, float u) {
        float open = smooth(u / 75.0F);
        if (open <= 0.01F) return;
        float cx = w / 2.0F, cy = h * 0.47F, eyeW = w * 0.62F, maxH = eyeW * 0.42F;
        float irisR = maxH * 0.42F;
        for (int x = (int) (-eyeW / 2); x < eyeW / 2; x += 3) {
            float ux = x / (eyeW / 2);
            float lid = maxH * 0.5F * open * (float) Math.pow(Math.max(0, 1 - ux * ux), 0.9);
            if (lid < 1) continue;
            float e = (float) Math.pow(Math.abs(ux), 3);                              // blood-red toward the corners
            int sr = (int) Mth.lerp(e, 236, 140), sg = (int) Mth.lerp(e, 224, 14), sb = (int) Mth.lerp(e, 208, 14);
            g.fill((int) (cx + x), (int) (cy - lid), (int) (cx + x + 3), (int) (cy + lid), 0xFF000000 | sr << 16 | sg << 8 | sb);
            float ax = Math.abs(x);
            if (ax < irisR) {                                                          // iris, clipped by the eyelids
                float half = (float) Math.sqrt(irisR * irisR - ax * ax);
                float vis = Math.min(half, lid);
                float rr = ax / irisR;
                int ir = (int) Mth.lerp(rr, 255, 150), ig = (int) Mth.lerp(rr, 176, 24), ib = (int) Mth.lerp(rr, 24, 0);
                g.fill((int) (cx + x), (int) (cy - vis), (int) (cx + x + 3), (int) (cy + vis), 0xFF000000 | ir << 16 | ig << 8 | ib);
                float wp = irisR * 0.13F * (1 + 0.25F * (float) Math.sin(u * 0.08F));
                if (ax < wp) {                                                         // vertical slit pupil
                    float ph = Math.min(irisR * 0.95F * (float) Math.sqrt(1 - (ax / wp) * (ax / wp)), lid);
                    g.fill((int) (cx + x), (int) (cy - ph), (int) (cx + x + 3), (int) (cy + ph), 0xFF000000);
                }
            }
        }
    }
}
