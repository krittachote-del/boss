package com.example.godboss;

import com.example.godboss.entity.GodBossEntity;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Position, status and teleport state of the boss can never be changed by anyone. */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class BossProtectionEvents {
    private BossProtectionEvents() {}

    /** Ender pearls, chorus fruit, /tp, endermen-style teleports... */
    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof GodBossEntity) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof GodBossEntity) event.setCanceled(true);
    }
}
