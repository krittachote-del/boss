package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A glitching "INFINITY" error that flashes on the attacker's screen every time the boss is hit.
 * The text jitters, splits into red/cyan channels and randomly corrupts characters.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class InfinityOverlay {
    private static final int DURATION = 30;
    private static final String GLITCH = "#@%&?!/\\|01$*";
    private static final String[] ERRORS = {"DAMAGE = NaN", "ERR_HP_UNDEFINED", "0xFFFFFFFF", "ACCESS DENIED", "HP = \u221E", "NULL_REFERENCE"};
    private static final RandomSource RND = RandomSource.create();
    private static int ticks;

    private InfinityOverlay() {}

    public static void trigger() { ticks = DURATION; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && ticks > 0) ticks--;
    }

    private static String corrupt(String s, float chance) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            b.append(c != ' ' && RND.nextFloat() < chance ? GLITCH.charAt(RND.nextInt(GLITCH.length())) : c);
        }
        return b.toString();
    }

    private static void draw(GuiGraphics g, Font font, String text, float x, float y, float scale, int rgb, int alpha) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, text, -font.width(text) / 2, 0, (Math.max(alpha, 8) << 24) | rgb, false);
        g.pose().popPose();
    }

    public static final IGuiOverlay OVERLAY = (gui, g, partialTick, w, h) -> {
        if (ticks <= 0) return;
        Font font = Minecraft.getInstance().font;
        float life = (ticks - partialTick) / DURATION;
        int alpha = (int) (255 * Math.min(1.0F, life * 1.6F));
        float cx = w / 2.0F, cy = h * 0.30F;
        float jitter = 2 + 10 * life;
        float jx = (RND.nextFloat() - 0.5F) * jitter, jy = (RND.nextFloat() - 0.5F) * jitter * 0.5F;
        String main = corrupt("INFINITY", RND.nextFloat() < 0.5F ? 0.15F : 0.0F);
        float scale = 5.0F + (RND.nextFloat() < 0.2F ? 1.0F : 0.0F);

        draw(g, font, main, cx + jx - 4, cy + jy, scale, 0xFF0030, alpha / 2);     // red channel
        draw(g, font, main, cx + jx + 4, cy + jy, scale, 0x00FFFF, alpha / 2);     // cyan channel
        draw(g, font, main, cx + jx, cy + jy, scale, 0xFFFFFF, alpha);
        draw(g, font, "\u221E", cx + (RND.nextFloat() - 0.5F) * 30, cy + 52, 3.0F, 0xFFD54A, alpha);
        for (int i = 0; i < 3; i++) {                                                   // scattered error lines
            String e = corrupt(ERRORS[RND.nextInt(ERRORS.length)], 0.1F);
            draw(g, font, e, cx + (RND.nextFloat() - 0.5F) * 260, cy + 70 + RND.nextInt(60), 1.2F, 0xFF3355, alpha);
        }
    };
}
