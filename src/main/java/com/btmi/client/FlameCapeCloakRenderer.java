package com.btmi.client;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import com.btmi.BTMI;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

@EventBusSubscriber(modid = BTMI.MODID, value = Dist.CLIENT)
public final class FlameCapeCloakRenderer {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_cape_cloak.png");
    private static final ResourceLocation EMBERS =
            ResourceLocation.fromNamespaceAndPath(BTMI.MODID, "textures/entity/flame_cape_embers.png");
    private static final Set<AbstractClientPlayer> PATCHED_RENDERED =
            Collections.newSetFromMap(new WeakHashMap<>());

    private FlameCapeCloakRenderer() {
    }

    static boolean isCapeEquipped(AbstractClientPlayer player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).is(BTMI.FLAME_CAPE.get());
    }

    static void markPatchedRendered(AbstractClientPlayer player) {
        PATCHED_RENDERED.add(player);
    }

    static void drawCape(PoseStack poseStack, MultiBufferSource buffer, Vec3[][] grid, float time) {
        Matrix4f matrix = poseStack.last().pose();
        PoseStack.Pose pose = poseStack.last();
        drawCloth(buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), matrix, pose, grid, 255, 255, 255, -1.0F, true);
        drawCloth(buffer.getBuffer(RenderType.entityTranslucent(EMBERS)), matrix, pose, grid, 255, 238, 210, time, false);
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        if (!isCapeEquipped(player)) {
            return;
        }
        if (PATCHED_RENDERED.remove(player)) {
            return;
        }
        float partialTick = event.getPartialTick();
        Vec3[][] grid = FlameCapeShape.grid(player, partialTick);
        float time = player.tickCount + partialTick;

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        applyPlayerTransform(player, event.getRenderer(), partialTick, poseStack);
        drawCape(poseStack, event.getMultiBufferSource(), grid, time);
        poseStack.popPose();
    }

    private static void applyPlayerTransform(AbstractClientPlayer player, PlayerRenderer renderer,
                                             float partialTick, PoseStack poseStack) {
        float scale = player.getScale();
        poseStack.scale(scale, scale, scale);
        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        float swimAmount = player.getSwimAmount(partialTick);
        float viewXRot = player.getViewXRot(partialTick);
        if (player.isFallFlying()) {
            float fallTicks = player.getFallFlyingTicks() + partialTick;
            float tilt = Mth.clamp(fallTicks * fallTicks / 100.0F, 0.0F, 1.0F);
            if (!player.isAutoSpinAttack()) {
                poseStack.mulPose(Axis.XP.rotationDegrees(tilt * (-90.0F - viewXRot)));
            }
            Vec3 view = player.getViewVector(partialTick);
            Vec3 motion = player.getDeltaMovementLerped(partialTick);
            double motionSqr = motion.horizontalDistanceSqr();
            double viewSqr = view.horizontalDistanceSqr();
            if (motionSqr > 0.0D && viewSqr > 0.0D) {
                double dot = motion.x * view.x + motion.z * view.z;
                double cos = dot / Math.sqrt(motionSqr * viewSqr);
                double cross = motion.x * view.z - motion.z * view.x;
                poseStack.mulPose(Axis.YP.rotation((float) (Math.signum(cross) * Math.acos(cos))));
            }
        } else if (swimAmount > 0.0F) {
            float target = (player.isInWater()
                    || player.isInFluidType((fluidType, height) -> player.canSwimInFluidType(fluidType)))
                    ? -90.0F - player.getXRot() : -90.0F;
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(swimAmount, 0.0F, target)));
            if (player.isVisuallySwimming()) {
                poseStack.translate(0.0F, -1.0F, 0.3F);
            }
        }

        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        renderer.getModel().body.translateAndRotate(poseStack);
    }

    private static void drawCloth(VertexConsumer consumer, Matrix4f matrix, PoseStack.Pose pose,
                                  Vec3[][] grid, int r, int g, int b, float time, boolean doubleSided) {
        for (int i = 0; i < FlameCapeShape.COLS; i++) {
            for (int j = 0; j < FlameCapeShape.ROWS; j++) {
                Vec3 a = grid[i][j];
                Vec3 bb = grid[i + 1][j];
                Vec3 c = grid[i + 1][j + 1];
                Vec3 d = grid[i][j + 1];
                Vec3 normal = normalOf(a, bb, c, d);
                float u0 = i / (float) FlameCapeShape.COLS;
                float u1 = (i + 1) / (float) FlameCapeShape.COLS;
                float v0 = j / (float) FlameCapeShape.ROWS;
                float v1 = (j + 1) / (float) FlameCapeShape.ROWS;
                int aA = !doubleSided ? emberAlpha(time, u0, v0) : 255;
                int aB = !doubleSided ? emberAlpha(time, u1, v0) : 255;
                int aC = !doubleSided ? emberAlpha(time, u1, v1) : 255;
                int aD = !doubleSided ? emberAlpha(time, u0, v1) : 255;
                vertex(consumer, matrix, pose, a, u0, v0, normal, r, g, b, aA);
                vertex(consumer, matrix, pose, bb, u1, v0, normal, r, g, b, aB);
                vertex(consumer, matrix, pose, c, u1, v1, normal, r, g, b, aC);
                vertex(consumer, matrix, pose, d, u0, v1, normal, r, g, b, aD);
                if (doubleSided) {
                    vertex(consumer, matrix, pose, d, u0, v1, normal, r, g, b, aD);
                    vertex(consumer, matrix, pose, c, u1, v1, normal, r, g, b, aC);
                    vertex(consumer, matrix, pose, bb, u1, v0, normal, r, g, b, aB);
                    vertex(consumer, matrix, pose, a, u0, v0, normal, r, g, b, aA);
                }
            }
        }
    }

    private static Vec3 normalOf(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        Vec3 normal = b.subtract(a).cross(d.subtract(a));
        if (normal.lengthSqr() > 1.0E-8D) {
            return normal.normalize();
        }
        return new Vec3(0.0D, 0.0D, 1.0D);
    }

    private static int emberAlpha(float time, float u, float v) {
        float wave = 0.55F + 0.45F * Mth.sin(time * 0.20F + v * 10.0F - u * 5.0F);
        return (int) (Mth.clamp(wave, 0.0F, 1.0F) * 255.0F);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, PoseStack.Pose pose,
                               Vec3 point, float u, float v, Vec3 normal, int r, int g, int b, int a) {
        consumer.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
