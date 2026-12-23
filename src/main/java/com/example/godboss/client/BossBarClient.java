package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Phase 2 boss bar: flickers black / white, and the name is black and written in the "Standard Galactic" script
 * (the enchanting-table font, minecraft:alt), so it cannot be read.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class BossBarClient {
    private static final String PHASE2_KEY = "entity.godboss.god_boss.phase2";
    private static final Style UNREADABLE = Style.EMPTY.withFont(new ResourceLocation("minecraft", "alt")).withColor(0x000000);

    private BossBarClient() {}

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!(event.getBossEvent().getName().getContents() instanceof TranslatableContents tc) || !PHASE2_KEY.equals(tc.getKey())) return;
        event.setCanceled(true);                                                   // draw our own bar instead of the vanilla one

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        int x = event.getX(), y = event.getY();
        long tick = mc.level != null ? mc.level.getGameTime() : 0;
        boolean flip = (tick / 6) % 2 == 0;
        int fg = flip ? 0xFFFFFFFF : 0xFF000000, bg = flip ? 0xFF000000 : 0xFFFFFFFF;

        g.fill(x - 2, y - 2, x + 184, y + 7, fg);                                  // outline
        g.fill(x, y, x + 182, y + 5, bg);
        g.fill(x, y, x + (int) (182 * event.getBossEvent().getProgress()), y + 5, fg);

        Component name = Component.translatable(PHASE2_KEY).withStyle(UNREADABLE);
        int tw = font.width(name), cx = x + 91;
        g.fill(cx - tw / 2 - 4, y - 13, cx + tw / 2 + 4, y - 3, 0xFFFFFFFF);       // white label so the black name stays visible
        g.drawString(font, name, cx - tw / 2, y - 12, 0x000000, false);
        event.setIncrement(event.getIncrement());
    }
}
