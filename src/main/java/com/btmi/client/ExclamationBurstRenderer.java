package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.ExclamationBurst;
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

public class ExclamationBurstRenderer extends EntityRenderer<ExclamationBurst> {
    private static final ResourceLocation BURST =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/exclamation_burst.png");
    private static final ResourceLocation RING =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/exclamation_ring.png");

    public ExclamationBurstRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ExclamationBurst entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ExclamationBurst entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        if (entity.ground()) {
            renderGroundRings(entity, age, pose, buffer);
        } else {
            renderBurst(entity, age, pose, buffer);
        }
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private void renderBurst(ExclamationBurst entity, float age, PoseStack pose, MultiBufferSource buffer) {
        float t = Mth.clamp(age / ExclamationBurst.LIFE, 0.0F, 1.0F);
        float fade = (1.0F - t) * (1.0F - t);
        if (fade <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float size = entity.size();

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(age * 2.5F + entity.getId() * 37.0F));
        float burstScale = size * (0.35F + 0.85F * ease);
        pose.scale(burstScale, burstScale, 1.0F);
        VertexConsumer burstConsumer = buffer.getBuffer(RenderType.entityTranslucent(BURST));
        drawQuad(burstConsumer, pose.last().pose(), 255, 246, 222, (int) (fade * 255.0F));
        pose.popPose();

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(-age * 3.5F - entity.getId() * 23.0F));
        float ringScale = size * (0.55F + 1.15F * ease);
        pose.scale(ringScale, ringScale, 1.0F);
        VertexConsumer ringConsumer = buffer.getBuffer(RenderType.entityTranslucent(RING));
        drawQuad(ringConsumer, pose.last().pose(), 255, 225, 190, (int) (fade * 235.0F));
        pose.popPose();
    }

    private void renderGroundRings(ExclamationBurst entity, float age, PoseStack pose, MultiBufferSource buffer) {
        VertexConsumer ringConsumer = buffer.getBuffer(RenderType.entityTranslucent(RING));
        for (int wave = 0; wave < 2; wave++) {
            float waveAge = age - wave * 1.5F;
            float t = Mth.clamp(waveAge / (ExclamationBurst.LIFE + 4.0F), 0.0F, 1.0F);
            if (waveAge < 0.0F || t >= 1.0F) {
                continue;
            }
            float fade = (1.0F - t) * (1.0F - t) * (wave == 0 ? 0.95F : 0.62F);
            if (fade <= 0.01F) {
                continue;
            }
            float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
            float scale = entity.size() * (wave == 0 ? 0.45F + 2.0F * ease : 0.35F + 1.55F * ease);
            float spin = age * (wave == 0 ? 5.0F : -7.0F) + entity.getId() * 19.0F;
            pose.pushPose();
            pose.translate(0.0F, 0.02F + wave * 0.015F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            pose.scale(scale, scale, 1.0F);
            drawQuad(ringConsumer, pose.last().pose(), 255, 222, 186, (int) (fade * 255.0F));
            pose.popPose();
        }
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
    public ResourceLocation getTextureLocation(ExclamationBurst entity) {
        return BURST;
    }
}
