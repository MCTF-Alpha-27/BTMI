package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.ScarletPulse;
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

public class ScarletPulseRenderer extends EntityRenderer<ScarletPulse> {
    private static final ResourceLocation WAVE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/scarlet_fang_wave.png");

    public ScarletPulseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ScarletPulse entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ScarletPulse entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick - entity.delayTicks();
        if (age < 0.0F || age > ScarletPulse.LIFE) {
            return;
        }
        float t = Mth.clamp(age / ScarletPulse.LIFE, 0.0F, 1.0F);
        float fade = (1.0F - t) * (1.0F - t);
        if (fade <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float radius = Mth.lerp(ease, entity.startRadius(), entity.endRadius());
        int alpha = (int) (fade * 235.0F);
        float spin = age * 9.0F + entity.getId() * 23.0F + entity.delayTicks() * 31.0F;

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(WAVE));
        pose.pushPose();
        pose.translate(0.0F, 0.05F + entity.delayTicks() * 0.008F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(radius, radius, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 224, 230, alpha);
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, 0.045F + entity.delayTicks() * 0.008F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-spin * 0.7F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        float echo = radius * 0.82F;
        pose.scale(echo, echo, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 132, 152, (int) (fade * fade * 150.0F));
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
    public ResourceLocation getTextureLocation(ScarletPulse entity) {
        return WAVE;
    }
}
