package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class GodBossModel extends GeoModel<GodBossEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(GodBossMod.MOD_ID, "geo/boss_model.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(GodBossMod.MOD_ID, "textures/entity/boss.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(GodBossMod.MOD_ID, "animations/boss.animation.json");

    @Override public ResourceLocation getModelResource(GodBossEntity animatable) { return MODEL; }
    @Override public ResourceLocation getTextureResource(GodBossEntity animatable) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(GodBossEntity animatable) { return ANIMATION; }
}
