package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.FlameButterflySigil;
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

public class FlameButterflySigilRenderer extends EntityRenderer<FlameButterflySigil> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_butterfly_sigil.png");

    public FlameButterflySigilRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(FlameButterflySigil entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(FlameButterflySigil entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        float t = Mth.clamp(age / FlameButterflySigil.LIFE, 0.0F, 1.0F);
        float fadeIn = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        float fadeOut = (1.0F - t) * (1.0F - t);
        float alpha = fadeIn * fadeOut;
        if (alpha <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float scale = 1.55F + 1.25F * ease;
        float pulse = 1.0F + 0.045F * Mth.sin(age * 0.55F);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));

        pose.pushPose();
        pose.translate(0.0F, 0.045F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(age * 4.5F + entity.getId() * 17.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(scale * pulse, scale * pulse, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 238, 214, (int) (alpha * 255.0F));
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, 0.055F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-age * 2.8F - entity.getId() * 11.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        float halo = scale * 1.14F * (1.0F + 0.06F * Mth.sin(age * 0.4F + 1.2F));
        pose.scale(halo, halo, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 160, 96, (int) (alpha * alpha * 120.0F));
        pose.popPose();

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
    public ResourceLocation getTextureLocation(FlameButterflySigil entity) {
        return TEXTURE;
    }
}
