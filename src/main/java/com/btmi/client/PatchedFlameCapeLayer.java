package com.btmi.client;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

public final class PatchedFlameCapeLayer extends PatchedLayer<AbstractClientPlayer,
        AbstractClientPlayerPatch<AbstractClientPlayer>,
        PlayerModel<AbstractClientPlayer>,
        RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> {
    private static final int CHEST_JOINT = 8;
    private static final Set<Object> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());

    public static void register() {
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(event -> {
            var renderer = event.get(EntityType.PLAYER);
            if (renderer instanceof PPlayerRenderer playerRenderer && INSTALLED.add(playerRenderer)) {
                playerRenderer.addCustomLayer(new PatchedFlameCapeLayer());
            }
        });
    }

    @Override
    protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch,
                               AbstractClientPlayer player,
                               RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> originalLayer,
                               PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                               OpenMatrix4f[] jointMatrices, float ageInTicks, float netHeadYaw,
                               float headPitch, float partialTick) {
        if (!FlameCapeCloakRenderer.isCapeEquipped(player)) {
            return;
        }
        FlameCapeCloakRenderer.markPatchedRendered(player);

        OpenMatrix4f matrix = new OpenMatrix4f();
        matrix.scale(new Vec3f(-0.9F, -0.9F, 0.9F));
        matrix.translate(new Vec3f(0.0F, -0.5F, -0.1F));
        matrix.mulFront(jointMatrices[CHEST_JOINT]);

        poseStack.pushPose();
        MathUtils.mulStack(poseStack, matrix);
        Vec3[][] grid = FlameCapeShape.grid(player, partialTick);
        FlameCapeCloakRenderer.drawCape(poseStack, buffer, grid, player.tickCount + partialTick);
        poseStack.popPose();
    }
}
