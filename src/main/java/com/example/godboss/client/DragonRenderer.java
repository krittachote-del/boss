package com.example.godboss.client;

import com.example.godboss.entity.CelestialDragonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** The model is ~20 blocks long; it is drawn 8x bigger (about 160 blocks) and tilted to follow its flight path. */
public class DragonRenderer extends GeoEntityRenderer<CelestialDragonEntity> {
    public DragonRenderer(EntityRendererProvider.Context context) {
        super(context, new DragonModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(8.0F);
        this.shadowRadius = 0.0F;
    }

    @Override
    protected void applyRotations(CelestialDragonEntity animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(animatable, poseStack, ageInTicks, rotationYaw, partialTick);
        float pitch = Mth.lerp(partialTick, animatable.xRotO, animatable.getXRot());
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));                 // nose follows the climb / dive
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, CelestialDragonEntity animatable, BakedGeoModel model,
                                    boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        float g = Math.max(animatable.getGrow(), 0.02F);
        super.scaleModelForRender(widthScale * g, heightScale * g, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }

    @Override protected int getBlockLightLevel(CelestialDragonEntity entity, BlockPos pos) { return 15; }
    @Override protected int getSkyLightLevel(CelestialDragonEntity entity, BlockPos pos) { return 15; }
}
