package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** God Power on the client: the wheel key, the "GOD" heart bar, and hiding the bodies that have been replaced by an avatar. */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, value = Dist.CLIENT)
public final class GodClientEvents {
    /** Players whose own model is replaced by a boss avatar. */
    private static final Set<UUID> TRANSFORMED = new HashSet<>();

    private GodClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        TRANSFORMED.clear();
        if (mc.level == null || mc.player == null) { ClientGodState.set(false, 0); return; }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof GodBossEntity b && !b.isRemoved()) b.getOwnerUuid().ifPresent(TRANSFORMED::add);
        }
        while (GodKeys.WHEEL.consumeClick()) {
            if (ClientGodState.isEnabled() && mc.screen == null) mc.setScreen(new GodWheelScreen());
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (TRANSFORMED.contains(event.getEntity().getUUID())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && TRANSFORMED.contains(mc.player.getUUID())) event.setCanceled(true);
    }

    /** The heart bar becomes a glitching "GOD" (black in Phase 2). */
    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!ClientGodState.isEnabled() || !event.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_HEALTH.id())) return;
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int w = event.getWindow().getGuiScaledWidth(), h = event.getWindow().getGuiScaledHeight();
        float cx = w / 2.0F - 91 + 40, cy = h - 35;
        if (ClientGodState.getForm() == 2) {
            GlitchText.draw(g, font, "GOD", cx + 1, cy + 1, 1.9F, 0xFFFFFF, 190, 0.25F, 3, false);   // pale underlay so black stays readable
            GlitchText.draw(g, font, "GOD", cx, cy, 1.9F, 0x000000, 255, 0.25F, 3, false);
        } else {
            GlitchText.draw(g, font, "GOD", cx, cy, 1.9F, 0xFFE27A, 255, 0.25F, 3, true);
        }
    }
}
