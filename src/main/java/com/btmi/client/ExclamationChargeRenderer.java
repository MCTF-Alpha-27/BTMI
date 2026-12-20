package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.ExclamationCharge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ExclamationChargeRenderer extends EntityRenderer<ExclamationCharge> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/exclamation_charge.png");

    public ExclamationChargeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ExclamationCharge entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ExclamationCharge entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        float charge = Mth.clamp(entity.charge(), 0.0F, 1.0F);
        float pulse = 1.0F + 0.05F * Mth.sin(age * 0.85F);
        float scale = (0.55F + charge * 0.65F) * pulse;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(age * 4.5F));
        pose.scale(scale, scale, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 232, 205, 232);
        pose.popPose();

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(-age * 7.0F - charge * 35.0F));
        float innerScale = scale * (0.62F + 0.12F * Mth.sin(age * 0.6F));
        pose.scale(innerScale, innerScale, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 255, 238, (int) (150 + charge * 90));
        pose.popPose();

        if (charge >= 0.999F) {
            float ringScale = scale * (1.12F + 0.09F * Mth.sin(age * 0.9F));
            pose.pushPose();
            pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotationDegrees(-age * 11.0F));
            pose.scale(ringScale, ringScale, 1.0F);
            drawQuad(consumer, pose.last().pose(), 255, 210, 150, 120);
            pose.popPose();
        }

        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private static void drawQuad(VertexConsumer consumer, Matrix4f matrix, int r, int g, int b, int a) {
        vertex(consumer, matrix, -1.0F, -1.0F, 0.0F, 0.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, 1.0F, -1.0F, 0.0F, 1.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, -1.0F, 1.0F, 0.0F, 0.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, -1.0F, 1.0F, 0.0F, 0.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, 1.0F, -1.0F, 0.0F, 1.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, -1.0F, -1.0F, 0.0F, 0.0F, 1.0F, r, g, b, a);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z,
                               float u, float v, int r, int g, int b, int a) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(ExclamationCharge entity) {
        return TEXTURE;
    }
}
