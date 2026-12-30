package com.example.godboss.client;

import net.minecraft.client.Minecraft;

/** Client-only entry points, always reached through DistExecutor so the dedicated server never loads them. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void onGodState(boolean enabled, int form, boolean open) {
        ClientGodState.set(enabled, form);
        if (open && enabled) Minecraft.getInstance().setScreen(new GodWheelScreen());
    }

    public static void onBossHit(int attackerId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == attackerId) {
            InfinityOverlay.trigger();
        }
    }
}
