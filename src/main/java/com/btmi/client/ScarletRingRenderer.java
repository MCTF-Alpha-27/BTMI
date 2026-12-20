package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.ScarletRing;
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

public class ScarletRingRenderer extends EntityRenderer<ScarletRing> {
    private static final ResourceLocation RING =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/scarlet_fang_ring.png");
    private static final ResourceLocation BURST =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/scarlet_fang_burst.png");
    private static final ResourceLocation BLADE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/scarlet_fang_blade.png");
    private static final float FANG_RADIUS = 2.2F;
    private static final int FANG_COUNT = 8;

    public ScarletRingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ScarletRing entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ScarletRing entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        if (age < ScarletRing.SPIN_TICKS) {
            renderSpin(entity, age, pose, buffer);
        } else {
            renderBurst(entity, age - ScarletRing.SPIN_TICKS, pose, buffer);
        }
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private void renderSpin(ScarletRing entity, float age, PoseStack pose, MultiBufferSource buffer) {
        float t = Mth.clamp(age / ScarletRing.SPIN_TICKS, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float radius = 0.9F + 1.4F * ease;
        int ringAlpha = (int) ((0.28F + 0.72F * ease) * 225.0F);

        pose.pushPose();
        pose.translate(0.0F, 0.04F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-age * 9.0F - entity.getId() * 13.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(radius, radius, 1.0F);
        drawQuad(buffer.getBuffer(RenderType.entityTranslucent(RING)), pose.last().pose(),
                255, 196, 206, ringAlpha);
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, 1.05F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(age * 34.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        float chestRadius = radius * 0.86F;
        pose.scale(chestRadius, chestRadius, 1.0F);
        drawQuad(buffer.getBuffer(RenderType.entityTranslucent(RING)), pose.last().pose(),
                255, 138, 158, (int) (ringAlpha * 0.62F));
        pose.popPose();

        float orbitRadius = FANG_RADIUS * (0.5F + 0.5F * ease);
        float fangScale = 0.55F + 0.45F * ease;
        int fangAlpha = (int) ((0.30F + 0.70F * ease) * 245.0F);
        VertexConsumer bladeConsumer = buffer.getBuffer(RenderType.entityTranslucent(BLADE));
        for (int i = 0; i < FANG_COUNT; i++) {
            double angle = age * 0.7D + i * (Math.PI * 2.0D / FANG_COUNT);
            float x = (float) (Math.cos(angle) * orbitRadius);
            float z = (float) (Math.sin(angle) * orbitRadius);
            float y = 1.05F + (float) Math.sin(age * 0.42F + i * 1.7F) * 0.12F;
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(age * 0.5F + i * 0.9F) * 10.0F));
            pose.scale(0.44F * fangScale, 0.98F * fangScale, 1.0F);
            drawQuad(bladeConsumer, pose.last().pose(), 255, 232, 236, fangAlpha);
            pose.popPose();
        }
    }

    private void renderBurst(ScarletRing entity, float age, PoseStack pose, MultiBufferSource buffer) {
        float t = Mth.clamp(age / (ScarletRing.LIFE - ScarletRing.SPIN_TICKS), 0.0F, 1.0F);
        float fade = (1.0F - t) * (1.0F - t);
        if (fade <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);

        pose.pushPose();
        pose.translate(0.0F, 0.06F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(age * 14.0F + entity.getId() * 9.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        float groundScale = 2.3F + 2.8F * ease;
        pose.scale(groundScale, groundScale, 1.0F);
        drawQuad(buffer.getBuffer(RenderType.entityTranslucent(RING)), pose.last().pose(),
                255, 222, 228, (int) (fade * 230.0F));
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, 1.1F, 0.0F);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees((age * 7.0F + entity.getId() * 31.0F) % 360.0F));
        float burstScale = 1.4F + 4.4F * ease;
        pose.scale(burstScale * 1.15F, burstScale, 1.0F);
        drawQuad(buffer.getBuffer(RenderType.entityTranslucent(BURST)), pose.last().pose(),
                255, 236, 240, (int) (fade * 255.0F));
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, 1.1F, 0.0F);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F - age * 5.0F - entity.getId() * 17.0F));
        float echoScale = 0.9F + 2.6F * ease;
        pose.scale(echoScale, echoScale, 1.0F);
        drawQuad(buffer.getBuffer(RenderType.entityTranslucent(BURST)), pose.last().pose(),
                255, 150, 168, (int) (fade * fade * 175.0F));
        pose.popPose();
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
    public ResourceLocation getTextureLocation(ScarletRing entity) {
        return RING;
    }
}
