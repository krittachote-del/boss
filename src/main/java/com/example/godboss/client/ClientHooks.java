package com.example.godboss.client;

import net.minecraft.client.Minecraft;

/** Client-only entry points, always reached through DistExecutor so the dedicated server never loads them. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void onBossHit(int attackerId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == attackerId) {
            InfinityOverlay.trigger();
        }
    }
}
