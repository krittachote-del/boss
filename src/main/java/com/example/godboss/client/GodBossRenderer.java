package com.example.godboss.client;

import com.example.godboss.config.GodBossConfig;
import com.example.godboss.entity.GodBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class GodBossRenderer extends GeoEntityRenderer<GodBossEntity> {
    public GodBossRenderer(EntityRendererProvider.Context context) {
        super(context, new GodBossModel());
        // Pixels that are non-transparent in textures/entity/boss_glowmask.png glow at full brightness, even in the dark.
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.0F;
        if (GodBossConfig.RENDER_SCALE_FALLBACK.get()) {
            withScale(GodBossConfig.BOSS_SCALE.get().floatValue());
        }
    }

    /** In first person the owner's own avatar would surround the camera, so it is not drawn for them. */
    @Override
    public boolean shouldRender(GodBossEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double camX, double camY, double camZ) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (entity.isAvatarOf(mc.player) && mc.options.getCameraType().isFirstPerson()) return false;
        return super.shouldRender(entity, frustum, camX, camY, camZ);
    }

    @Override protected int getBlockLightLevel(GodBossEntity entity, BlockPos pos) { return 15; }
    @Override protected int getSkyLightLevel(GodBossEntity entity, BlockPos pos) { return 15; }
}
