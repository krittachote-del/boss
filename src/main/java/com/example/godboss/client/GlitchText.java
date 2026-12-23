package com.example.godboss.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.RandomSource;

/** Shared "error" text renderer: jitter, RGB split and random character corruption. */
public final class GlitchText {
    private static final String NOISE = "#@%&?!/\\|01$*";
    private static final RandomSource RND = RandomSource.create();

    private GlitchText() {}

    public static RandomSource rnd() { return RND; }

    public static String corrupt(String s, float chance) {
        if (chance <= 0) return s;
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(c != ' ' && RND.nextFloat() < chance ? NOISE.charAt(RND.nextInt(NOISE.length())) : c);
        return b.toString();
    }

    private static void one(GuiGraphics g, Font font, String text, float x, float y, float scale, int rgb, int alpha) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, -font.width(text) / 2, -font.lineHeight / 2, (Math.max(alpha, 8) << 24) | (rgb & 0xFFFFFF), false);
        g.pose().popPose();
    }

    /** Centered glitch text. alpha 0..255. */
    public static void draw(GuiGraphics g, Font font, String text, float cx, float cy, float scale, int rgb, int alpha, float corruptChance, float jitter, boolean split) {
        String shown = corrupt(text, RND.nextFloat() < 0.5F ? corruptChance : 0);
        float jx = (RND.nextFloat() - 0.5F) * jitter, jy = (RND.nextFloat() - 0.5F) * jitter * 0.5F;
        if (split) {
            one(g, font, shown, cx + jx - scale, cy + jy, scale, 0xFF0030, alpha / 2);
            one(g, font, shown, cx + jx + scale, cy + jy, scale, 0x00FFFF, alpha / 2);
        }
        one(g, font, shown, cx + jx, cy + jy, scale, rgb, alpha);
    }
}
