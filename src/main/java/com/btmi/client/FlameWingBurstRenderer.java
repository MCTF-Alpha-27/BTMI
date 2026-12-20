package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.entity.FlameWingBurst;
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

public class FlameWingBurstRenderer extends EntityRenderer<FlameWingBurst> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_wing_burst.png");

    public FlameWingBurstRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(FlameWingBurst entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(FlameWingBurst entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.tickCount + partialTick - entity.delayTicks();
        if (age < 0.0F || age > FlameWingBurst.LIFE) {
            return;
        }
        float t = Mth.clamp(age / FlameWingBurst.LIFE, 0.0F, 1.0F);
        float fade = (1.0F - t) * (1.0F - t);
        if (fade <= 0.01F) {
            return;
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        float scale = entity.size() * (0.45F + 0.85F * ease);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(age * 4.0F + entity.getId() * 29.0F));
        pose.scale(scale, scale, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 246, 224, (int) (fade * 255.0F));
        pose.popPose();

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(-age * 2.5F - entity.getId() * 19.0F));
        float echo = scale * 1.18F;
        pose.scale(echo, echo, 1.0F);
        drawQuad(consumer, pose.last().pose(), 255, 160, 96, (int) (fade * fade * 120.0F));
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
    public ResourceLocation getTextureLocation(FlameWingBurst entity) {
        return TEXTURE;
    }
}
