package com.sweetboy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sweetboy.SweetBoyMod;
import com.sweetboy.entity.SweetBoyEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

public class SweetBoyRenderer extends MobRenderer<SweetBoyEntity, SweetBoyModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(SweetBoyMod.MODID, "textures/entity/sweet_boy.png");

    public SweetBoyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SweetBoyModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
        this.addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(SweetBoyEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(SweetBoyEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public void render(SweetBoyEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        if (entity.isSitting()) {
            poseStack.translate(0.0D, -0.55D, 0.0D);
        }
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        poseStack.popPose();
    }
}
