package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.FlameButterfly;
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

public class FlameButterflyRenderer extends EntityRenderer<FlameButterfly> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_butterfly_model.png");
    private static final ResourceLocation AURA =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_butterfly_aura.png");
    private static final float MODEL_SCALE = 1.2F;
    private static final float BODY_U0 = 0.0F / 16.0F;
    private static final float BODY_U1 = 2.0F / 16.0F;
    private static final float BODY_V0 = 0.0F / 16.0F;
    private static final float BODY_V1 = 6.0F / 16.0F;
    private static final float HEAD_U1 = 2.0F / 16.0F;
    private static final float HEAD_V1 = 1.5F / 16.0F;
    private static final float ANT_U0 = 14.0F / 16.0F;
    private static final float ANT_U1 = 16.0F / 16.0F;
    private static final float ANT_V1 = 2.0F / 16.0F;
    private static final float UPPER_U0 = 2.0F / 16.0F;
    private static final float UPPER_U1 = 8.0F / 16.0F;
    private static final float UPPER_V0 = 0.0F;
    private static final float UPPER_V1 = 6.0F / 16.0F;
    private static final float LOWER_U0 = 8.0F / 16.0F;
    private static final float LOWER_U1 = 14.0F / 16.0F;

    public FlameButterflyRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(FlameButterfly entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(FlameButterfly entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.translate(0.0F, Mth.sin(age * 0.24F + entity.getId() * 1.1F) * 0.045F, 0.0F);
        pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        drawAura(entity, age, pose, buffer);
        pose.popPose();

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.translate(0.0F, Mth.sin(age * 0.24F + entity.getId() * 1.1F) * 0.045F, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.20F + entity.getId() * 1.7F) * 9.0F));
        pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);

        float open = 0.5F + 0.5F * Mth.sin(age * 0.72F + entity.getId() * 1.3F);
        float flap = 5.0F + 40.0F * open;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        drawCuboid(consumer, pose, 7.35F, 3.5F, 7.55F, 8.65F, 12.5F, 8.45F,
                BODY_U0, BODY_V0, BODY_U1, BODY_V1);
        drawCuboid(consumer, pose, 7.55F, 12.5F, 7.65F, 8.45F, 13.4F, 8.35F,
                BODY_U0, BODY_V0, HEAD_U1, HEAD_V1);
        drawCuboid(consumer, pose, 7.2F, 13.4F, 7.8F, 7.5F, 15.3F, 8.05F,
                ANT_U0, 0.0F, ANT_U1, ANT_V1);
        drawCuboid(consumer, pose, 8.5F, 13.4F, 7.8F, 8.8F, 15.3F, 8.05F,
                ANT_U0, 0.0F, ANT_U1, ANT_V1);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(flap));
        drawWing(consumer, pose, 1.8F, 7.2F, 7.45F, 12.6F, 7.85F, 8.15F,
                UPPER_U1, UPPER_U0, UPPER_V0, UPPER_V1, true);
        drawWing(consumer, pose, 3.2F, 3.4F, 7.45F, 7.6F, 7.85F, 8.15F,
                LOWER_U1, LOWER_U0, UPPER_V0, UPPER_V1, true);
        pose.popPose();

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-flap));
        drawWing(consumer, pose, 8.55F, 7.2F, 14.2F, 12.6F, 7.85F, 8.15F,
                UPPER_U1, UPPER_U0, UPPER_V0, UPPER_V1, false);
        drawWing(consumer, pose, 8.55F, 3.4F, 12.8F, 7.6F, 7.85F, 8.15F,
                LOWER_U1, LOWER_U0, UPPER_V0, UPPER_V1, false);
        pose.popPose();

        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private void drawAura(FlameButterfly entity, float age, PoseStack pose, MultiBufferSource buffer) {
        VertexConsumer auraConsumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(AURA));
        int pulse = (int) ((0.62F + 0.38F * Mth.sin(age * 0.34F + entity.getId() * 1.3F)) * 210.0F);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(age * 10.0F + entity.getId() * 37.0F));
        pose.scale(0.44F, 0.44F, 1.0F);
        auraQuad(auraConsumer, pose.last().pose(), 255, 214, 170, pulse);
        pose.popPose();

        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-age * 6.0F - entity.getId() * 23.0F));
        pose.scale(0.35F, 0.35F, 1.0F);
        auraQuad(auraConsumer, pose.last().pose(), 255, 150, 92, (int) (pulse * 0.55F));
        pose.popPose();
    }

    private static void auraQuad(VertexConsumer consumer, Matrix4f matrix, int r, int g, int b, int a) {
        consumer.addVertex(matrix, -1.0F, -1.0F, -0.02F).setColor(r, g, b, a).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, 1.0F, -1.0F, -0.02F).setColor(r, g, b, a).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, 1.0F, 1.0F, -0.02F).setColor(r, g, b, a).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, -1.0F, 1.0F, -0.02F).setColor(r, g, b, a).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, -1.0F, 1.0F, -0.02F).setColor(r, g, b, a).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, 1.0F, 1.0F, -0.02F).setColor(r, g, b, a).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, 1.0F, -1.0F, -0.02F).setColor(r, g, b, a).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(matrix, -1.0F, -1.0F, -0.02F).setColor(r, g, b, a).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
    }

    private static void drawCuboid(VertexConsumer consumer, PoseStack pose,
                                   float x0, float y0, float z0, float x1, float y1, float z1,
                                   float u0, float v0, float u1, float v1) {
        Matrix4f m = pose.last().pose();
        quad(consumer, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, u0, v0, u1, v1, 0.0F, 0.0F, -1.0F);
        quad(consumer, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, 0.0F, 0.0F, 1.0F);
        quad(consumer, m, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, u0, v0, u1, v1, -1.0F, 0.0F, 0.0F);
        quad(consumer, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 1.0F, 0.0F, 0.0F);
        quad(consumer, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, v0, u1, v1, 0.0F, -1.0F, 0.0F);
        quad(consumer, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, v0, u1, v1, 0.0F, 1.0F, 0.0F);
    }

    private static void drawWing(VertexConsumer consumer, PoseStack pose,
                                 float x0, float y0, float x1, float y1, float z0, float z1,
                                 float uInner, float uOuter, float vTop, float vBottom, boolean innerAtHighX) {
        Matrix4f m = pose.last().pose();
        float xi = innerAtHighX ? x1 : x0;
        float xo = innerAtHighX ? x0 : x1;
        drawWingFace(consumer, m, xi, xo, y0, y1, z0, uInner, uOuter, vTop, vBottom, -1.0F);
        drawWingFace(consumer, m, xi, xo, y0, y1, z1, uInner, uOuter, vTop, vBottom, 1.0F);
    }

    private static void drawWingFace(VertexConsumer consumer, Matrix4f m,
                                     float xi, float xo, float y0, float y1, float z,
                                     float uInner, float uOuter, float vTop, float vBottom, float normalZ) {
        vertex(consumer, m, xi, y0, z, uInner, vBottom, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xo, y0, z, uOuter, vBottom, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xo, y1, z, uOuter, vTop, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xi, y1, z, uInner, vTop, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xi, y1, z, uInner, vTop, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xo, y1, z, uOuter, vTop, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xo, y0, z, uOuter, vBottom, 0.0F, 0.0F, normalZ);
        vertex(consumer, m, xi, y0, z, uInner, vBottom, 0.0F, 0.0F, normalZ);
    }

    private static void quad(VertexConsumer consumer, Matrix4f m,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz) {
        vertex(consumer, m, x0, y0, z0, u0, v1, nx, ny, nz);
        vertex(consumer, m, x1, y1, z1, u1, v1, nx, ny, nz);
        vertex(consumer, m, x2, y2, z2, u1, v0, nx, ny, nz);
        vertex(consumer, m, x3, y3, z3, u0, v0, nx, ny, nz);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f m,
                               float px, float py, float pz, float u, float v,
                               float nx, float ny, float nz) {
        consumer.addVertex(m, (px - 8.0F) / 16.0F, (py - 8.0F) / 16.0F, (pz - 8.0F) / 16.0F)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(FlameButterfly entity) {
        return TEXTURE;
    }
}
