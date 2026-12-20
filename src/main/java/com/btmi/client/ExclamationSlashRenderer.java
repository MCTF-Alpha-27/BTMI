package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.ExclamationSlash;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.phys.Vec3;

public class ExclamationSlashRenderer extends EntityRenderer<ExclamationSlash> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/exclamation_slash.png");

    public ExclamationSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(ExclamationSlash entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(ExclamationSlash entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick;
        float t = Mth.clamp(age / ExclamationSlash.LIFE, 0.0F, 1.0F);
        float fade = (float) Math.pow(1.0F - t, 1.6D);
        if (fade <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t);
        double yawRad = Math.toRadians(entity.yaw());
        Vec3 forward = new Vec3(Math.sin(yawRad), 0.0D, -Math.cos(yawRad));
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        float half = entity.radius() * (0.85F + 0.25F * ease);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));
        Matrix4f matrix = pose.last().pose();

        drawFan(consumer, matrix, forward, right, half, 0.0F, 255, 244, 224, (int) (fade * 245.0F));
        drawFan(consumer, matrix, forward, right, half * 1.06F, 0.025F, 255, 195, 160, (int) (fade * 105.0F));

        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private static void drawFan(VertexConsumer consumer, Matrix4f matrix, Vec3 forward, Vec3 right,
                                float half, float y, int r, int g, int b, int a) {
        Vec3 p00 = corner(right, forward, half, -1.0D, 1.0D, y);
        Vec3 p10 = corner(right, forward, half, 1.0D, 1.0D, y);
        Vec3 p11 = corner(right, forward, half, 1.0D, -1.0D, y);
        Vec3 p01 = corner(right, forward, half, -1.0D, -1.0D, y);

        vertex(consumer, matrix, p00, 0.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, p10, 1.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, p11, 1.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, p01, 0.0F, 1.0F, r, g, b, a);

        vertex(consumer, matrix, p01, 0.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, p11, 1.0F, 1.0F, r, g, b, a);
        vertex(consumer, matrix, p10, 1.0F, 0.0F, r, g, b, a);
        vertex(consumer, matrix, p00, 0.0F, 0.0F, r, g, b, a);
    }

    private static Vec3 corner(Vec3 right, Vec3 forward, float half, double u, double v, float y) {
        return new Vec3(
                right.x * u * half + forward.x * v * half,
                y,
                right.z * u * half + forward.z * v * half);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 point,
                               float u, float v, int r, int g, int b, int a) {
        consumer.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(ExclamationSlash entity) {
        return TEXTURE;
    }
}
