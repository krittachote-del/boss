package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Phase 1 = golden form, Phase 2 = white form (different geometry, texture and animation file). */
public class GodBossModel extends GeoModel<GodBossEntity> {
    private static final ResourceLocation MODEL_1 = new ResourceLocation(GodBossMod.MOD_ID, "geo/boss_model.geo.json");
    private static final ResourceLocation MODEL_2 = new ResourceLocation(GodBossMod.MOD_ID, "geo/boss2_model.geo.json");
    private static final ResourceLocation TEXTURE_1 = new ResourceLocation(GodBossMod.MOD_ID, "textures/entity/boss.png");
    private static final ResourceLocation TEXTURE_2 = new ResourceLocation(GodBossMod.MOD_ID, "textures/entity/boss2.png");
    private static final ResourceLocation ANIMATION_1 = new ResourceLocation(GodBossMod.MOD_ID, "animations/boss.animation.json");
    private static final ResourceLocation ANIMATION_2 = new ResourceLocation(GodBossMod.MOD_ID, "animations/boss2.animation.json");

    @Override public ResourceLocation getModelResource(GodBossEntity e) { return e.getPhase() == 2 ? MODEL_2 : MODEL_1; }
    @Override public ResourceLocation getTextureResource(GodBossEntity e) { return e.getPhase() == 2 ? TEXTURE_2 : TEXTURE_1; }
    @Override public ResourceLocation getAnimationResource(GodBossEntity e) { return e.getPhase() == 2 ? ANIMATION_2 : ANIMATION_1; }
}
