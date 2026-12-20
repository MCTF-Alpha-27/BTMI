package com.btmi.client;

import com.btmi.BTMI;
import com.btmi.weapon.ModAnimations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

@EventBusSubscriber(modid = BTMI.MODID, value = Dist.CLIENT)
public final class DashCleaveClientAnimations {
    private static int probeTicks = -1;

    private DashCleaveClientAnimations() {
    }

    public static void play() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            BTMI.LOGGER.info("[dash_cleave] client play skipped: player null");
            return;
        }
        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(player);
        if (patch == null) {
            patch = EpicFightCapabilities.getCachedLocalPlayerPatch();
        }
        float clipTime = -1.0F;
        if (ModAnimations.DASH_CLEAVE != null) {
            clipTime = ModAnimations.DASH_CLEAVE.get().getAnimationClip().getClipTime();
        }
        BTMI.LOGGER.info("[dash_cleave] client play patch={} anim={} clipTime={} firstPerson={}",
                patch != null, ModAnimations.DASH_CLEAVE != null, clipTime,
                Minecraft.getInstance().options.getCameraType().isFirstPerson());
        if (patch == null) {
            return;
        }
        patch.playAnimationInClientSide(ModAnimations.DASH_CLEAVE, 0.0F);
        probeTicks = 0;
        BTMI.LOGGER.info("[dash_cleave] client immediate isPlaying={}",
                patch.getAnimator().isPlaying(ModAnimations.DASH_CLEAVE));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (probeTicks < 0) {
            return;
        }
        probeTicks++;
        if (probeTicks <= 18) {
            if (probeTicks == 2 || probeTicks == 6 || probeTicks == 10 || probeTicks == 12
                    || probeTicks == 14 || probeTicks == 16 || probeTicks == 18) {
                LocalPlayerPatch patch = EpicFightCapabilities.getCachedLocalPlayerPatch();
                if (patch == null) {
                    BTMI.LOGGER.info("[dash_cleave] client tick={} patch=null", probeTicks);
                    return;
                }
                ClientAnimator animator = patch.getClientAnimator();
                AnimationPlayer player = animator.baseLayer.animationPlayer;
                BTMI.LOGGER.info("[dash_cleave] client tick={} cur={} real={} next={} elapsed={} end={} priority={} motion={} comp={} air={} ground={}",
                        probeTicks,
                        name(player.getAnimation()),
                        name(player.getRealAnimation()),
                        name(animator.baseLayer.getNextAnimation()),
                        String.format("%.3f", player.getElapsedTime()),
                        player.isEnd(),
                        animator.baseLayer.getBaseLayerPriority(),
                        animator.currentMotion(),
                        animator.currentCompositeMotion(),
                        patch.isAirborneState(),
                        Minecraft.getInstance().player != null && Minecraft.getInstance().player.onGround());
            }
        }
        if (probeTicks >= 18) {
            probeTicks = -1;
        }
    }

    private static String name(AssetAccessor<?> accessor) {
        if (accessor == null) {
            return "null";
        }
        var id = accessor.registryName();
        return id == null ? "unnamed" : id.toString();
    }
}
