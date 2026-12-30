package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GOD_BOSS.get(), GodBossRenderer::new);
        event.registerEntityRenderer(ModEntities.SKILL_FX.get(), SkillFxRenderer::new);
        event.registerEntityRenderer(ModEntities.CELESTIAL_DRAGON.get(), DragonRenderer::new);
    }

    @SubscribeEvent
    public static void registerKeys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(GodKeys.WHEEL);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("infinity", InfinityOverlay.OVERLAY);
        event.registerAboveAll("cutscene", CutsceneOverlay.OVERLAY);
    }
}
