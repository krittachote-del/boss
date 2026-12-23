package com.example.godboss.client;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.SkillFxEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class SkillFxModel extends GeoModel<SkillFxEntity> {
    private static final ResourceLocation[] MODELS = new ResourceLocation[SkillFxEntity.NAMES.length];
    private static final ResourceLocation TEXTURE = new ResourceLocation(GodBossMod.MOD_ID, "textures/entity/fx.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(GodBossMod.MOD_ID, "animations/fx.animation.json");

    static {
        for (int i = 0; i < MODELS.length; i++) {
            MODELS[i] = new ResourceLocation(GodBossMod.MOD_ID, "geo/fx_" + SkillFxEntity.NAMES[i] + ".geo.json");
        }
    }

    @Override public ResourceLocation getModelResource(SkillFxEntity e) { return MODELS[e.getKind()]; }
    @Override public ResourceLocation getTextureResource(SkillFxEntity e) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(SkillFxEntity e) { return ANIMATION; }
}
