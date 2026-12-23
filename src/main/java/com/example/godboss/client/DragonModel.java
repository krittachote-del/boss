package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.CelestialDragonEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class DragonModel extends GeoModel<CelestialDragonEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(GodBossMod.MOD_ID, "geo/dragon.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(GodBossMod.MOD_ID, "textures/entity/dragon.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(GodBossMod.MOD_ID, "animations/dragon.animation.json");

    @Override public ResourceLocation getModelResource(CelestialDragonEntity e) { return MODEL; }
    @Override public ResourceLocation getTextureResource(CelestialDragonEntity e) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(CelestialDragonEntity e) { return ANIMATION; }
}
