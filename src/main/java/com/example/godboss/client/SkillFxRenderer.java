package com.example.godboss.client;

import com.example.godboss.entity.SkillFxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renders the 3D skill effects. The size comes from the entity (scripted by the boss), so one renderer serves every effect. */
public class SkillFxRenderer extends GeoEntityRenderer<SkillFxEntity> {
    public SkillFxRenderer(EntityRendererProvider.Context context) {
        super(context, new SkillFxModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.0F;
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, SkillFxEntity animatable, BakedGeoModel model,
                                    boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        float s = Math.max(animatable.getFxScale(), 0.001F);
        super.scaleModelForRender(widthScale * s, heightScale * s, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }

    @Override protected int getBlockLightLevel(SkillFxEntity entity, BlockPos pos) { return 15; }
    @Override protected int getSkyLightLevel(SkillFxEntity entity, BlockPos pos) { return 15; }
}
