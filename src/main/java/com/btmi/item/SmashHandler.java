package com.btmi.item;

import java.util.List;

import com.btmi.BTMI;
import com.btmi.Config;
import com.btmi.belltower.skill.BellTowerSkillScheduler;
import com.btmi.entity.ExclamationBurst;
import com.btmi.entity.ExclamationCharge;
import com.btmi.entity.ExclamationSlash;
import com.btmi.network.ShakePayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SmashHandler {
    private static final double BASE_REACH = 3.0D;
    private static final double CHARGE_REACH = 3.0D;
    private static final double BASE_HIT_RADIUS = 2.0D;
    private static final double CHARGE_HIT_RADIUS = 2.5D;
    private static final double SHAKE_RANGE = 48.0D;

    private SmashHandler() {
    }

    public static void updateCharge(ServerLevel level, Player player, float ratio) {
        ExclamationCharge existing = null;
        for (ExclamationCharge effect : level.getEntitiesOfClass(ExclamationCharge.class,
                player.getBoundingBox().inflate(8.0D), effect -> effect.isOwnedBy(player))) {
            if (existing == null) {
                existing = effect;
                effect.setCharge(ratio);
            } else {
                effect.discard();
            }
        }
        if (existing == null) {
            ExclamationCharge effect = new ExclamationCharge(level, player);
            effect.setCharge(ratio);
            level.addFreshEntity(effect);
        }
    }

    public static void clearCharge(ServerLevel level, Player player) {
        for (ExclamationCharge effect : level.getEntitiesOfClass(ExclamationCharge.class,
                player.getBoundingBox().inflate(8.0D), effect -> effect.isOwnedBy(player))) {
            effect.discard();
        }
    }

    public static void perform(ServerLevel level, Player player, ItemStack stack, int chargeTicks) {
        int minTicks = Config.MIN_CHARGE_TICKS.get();
        int maxTicks = Math.max(minTicks + 1, Config.MAX_CHARGE_TICKS.get());
        float intensity = Mth.clamp((chargeTicks - minTicks) / (float) (maxTicks - minTicks), 0.0F, 1.0F);

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = BASE_REACH + CHARGE_REACH * intensity;

        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, eye.add(look.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;
        Vec3 impact = hitBlock ? blockHit.getLocation() : eye.add(look.scale(reach));

        damageEntities(level, player, impact, look, intensity);
        if (Config.BREAK_BLOCKS.get()) {
            Vec3 breakPos = impact;
            boolean canBreak = hitBlock;
            if (!hitBlock) {
                double groundY = findGroundBelow(level, impact, 4.0D);
                if (!Double.isNaN(groundY)) {
                    breakPos = new Vec3(impact.x, groundY - 0.5D, impact.z);
                    canBreak = true;
                }
            }
            if (canBreak) {
                double radius = Mth.lerp(intensity, Config.MIN_CHARGE_RADIUS.get(), Config.MAX_CHARGE_RADIUS.get());
                destroyBlocks(level, player, breakPos, radius);
            }
        }

        clearCharge(level, player);
        spawnBurst(level, player, impact, intensity);
        playSounds(level, impact, intensity);
        sendScreenShake(level, impact, intensity);

        player.swing(InteractionHand.MAIN_HAND, true);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    private static void spawnBurst(ServerLevel level, Player player, Vec3 impact, float intensity) {
        float burstSize = (float) (1.35D + intensity * 2.35D);
        level.addFreshEntity(new ExclamationBurst(level, impact, burstSize, false));
        if (player instanceof ServerPlayer serverPlayer) {
            BellTowerSkillScheduler.later(serverPlayer, 3, p -> p.serverLevel().addFreshEntity(
                    new ExclamationBurst(p.serverLevel(), impact, burstSize * 0.68F, false)));
        }
        double groundY = findGroundBelow(level, impact);
        if (!Double.isNaN(groundY) && Math.abs(groundY - impact.y) <= 2.2D) {
            Vec3 groundPos = new Vec3(impact.x, groundY + 0.03D, impact.z);
            float groundSize = (float) (1.7D + intensity * 2.6D);
            level.addFreshEntity(new ExclamationBurst(level, groundPos, groundSize, true));
            if (player instanceof ServerPlayer serverPlayer) {
                BellTowerSkillScheduler.later(serverPlayer, 2, p -> p.serverLevel().addFreshEntity(
                        new ExclamationBurst(p.serverLevel(), groundPos, groundSize * 1.24F, true)));
            }
        }
    }

    private static double findGroundBelow(ServerLevel level, Vec3 impact) {
        return findGroundBelow(level, impact, 2.5D);
    }

    private static double findGroundBelow(ServerLevel level, Vec3 impact, double maxDrop) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(impact.x);
        int bz = Mth.floor(impact.z);
        int maxY = Mth.floor(impact.y + 1.0D);
        int minY = Mth.floor(impact.y - maxDrop);
        for (int y = maxY; y >= minY; y--) {
            pos.set(bx, y, bz);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.isSolidRender(level, pos)) {
                return y + 1.0D;
            }
        }
        return Double.NaN;
    }

    public static void homeRun(ServerLevel level, ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(BTMI.EXCLAMATION_MARK.get()) || player.getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        player.getCooldowns().addCooldown(stack.getItem(), Config.EXCLAMATION_HOMERUN_COOLDOWN.get());

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
        if (flatLook.lengthSqr() < 1.0E-6D) {
            flatLook = new Vec3(0.0D, 0.0D, 1.0D);
        }
        flatLook = flatLook.normalize();

        double radius = Config.EXCLAMATION_HOMERUN_RADIUS.get();
        double cosHalf = Math.cos(Math.toRadians(80.0D));
        float damage = Config.EXCLAMATION_HOMERUN_DAMAGE.get().floatValue();
        double knockback = Config.EXCLAMATION_HOMERUN_KNOCKBACK.get();

        AABB area = player.getBoundingBox().inflate(radius, 3.0D, radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity != player && entity.isAlive())) {
            Vec3 toTarget = target.getEyePosition().subtract(eye);
            if (toTarget.length() > radius) {
                continue;
            }
            Vec3 flat = new Vec3(toTarget.x, 0.0D, toTarget.z);
            if (flat.lengthSqr() < 1.0E-6D) {
                flat = flatLook;
            }
            flat = flat.normalize();
            if (flat.dot(flatLook) < cosHalf) {
                continue;
            }

            target.invulnerableTime = 0;
            target.hurt(level.damageSources().playerAttack(player), damage);
            target.push(flat.x * knockback, 1.1D, flat.z * knockback);
            target.hurtMarked = true;
            level.addFreshEntity(new ExclamationBurst(level,
                    target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D), 1.05F, false));
        }

        spawnHomeRunEffects(level, player, eye, flatLook, radius);
    }

    private static void spawnHomeRunEffects(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 flatLook, double radius) {
        float yaw = (float) (Mth.atan2(flatLook.x, -flatLook.z) * (180.0D / Math.PI));
        Vec3 center = eye.add(0.0D, -0.35D, 0.0D);

        level.addFreshEntity(new ExclamationSlash(level, center, yaw, (float) radius));
        BellTowerSkillScheduler.later(player, 2, p -> p.serverLevel().addFreshEntity(
                new ExclamationSlash(p.serverLevel(), center, yaw, (float) (radius * 1.12D))));
        BellTowerSkillScheduler.later(player, 4, p -> p.serverLevel().addFreshEntity(
                new ExclamationSlash(p.serverLevel(), center, yaw, (float) (radius * 1.26D))));

        level.addFreshEntity(new ExclamationBurst(level,
                player.position().add(0.0D, 0.04D, 0.0D), (float) (radius * 0.85D), true));
        Vec3 burstPos = center.add(flatLook.scale(radius * 0.35D));
        level.addFreshEntity(new ExclamationBurst(level, burstPos, (float) (radius * 0.42D), false));

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.6F, 0.65F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.45F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 1.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.3F, 0.85F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.4F, 0.9F);

        if (Config.SCREEN_SHAKE.get()) {
            float strength = (float) (Config.SHAKE_STRENGTH.get() * 1.0D);
            PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(), 40.0D,
                    new ShakePayload(player.getX(), player.getY(), player.getZ(), strength, 14));
        }
    }

    private static void damageEntities(ServerLevel level, Player player, Vec3 impact, Vec3 look, float intensity) {
        double radius = BASE_HIT_RADIUS + CHARGE_HIT_RADIUS * intensity;
        double multiplier = Mth.lerp(intensity,
                Config.MIN_CHARGE_DAMAGE_MULTIPLIER.get(), Config.MAX_CHARGE_DAMAGE_MULTIPLIER.get());
        float damage = (float) (ExclamationMarkItem.ATTACK_DAMAGE + 1.0D) * (float) multiplier;

        AABB area = new AABB(impact, impact).inflate(radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive());
        for (LivingEntity target : targets) {
            Vec3 offset = target.position().subtract(impact);
            double distance = offset.length();
            if (distance > radius) {
                continue;
            }
            Vec3 direction = distance < 1.0E-4D ? look : offset.normalize();
            double strength = 0.6D + 0.6D * intensity;

            target.invulnerableTime = 0;
            target.hurt(level.damageSources().playerAttack(player), damage);
            target.push(direction.x * strength, 0.35D + 0.45D * intensity, direction.z * strength);
            target.hurtMarked = true;
        }
    }

    private static void destroyBlocks(ServerLevel level, Player player, Vec3 impact, double radius) {
        int range = Mth.ceil(radius);
        double radiusSq = radius * radius;
        BlockPos center = BlockPos.containing(impact);
        boolean dropItems = Config.DROP_BLOCKS.get();
        int maxBlocks = Config.MAX_BLOCKS_BROKEN.get();
        int broken = 0;

        for (int dx = -range; dx <= range && broken < maxBlocks; dx++) {
            for (int dy = -range; dy <= range && broken < maxBlocks; dy++) {
                for (int dz = -range; dz <= range && broken < maxBlocks; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radiusSq) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.getDestroySpeed(level, pos) < 0.0F) {
                        continue;
                    }
                    if (dropItems) {
                        Block.dropResources(state, level, pos, level.getBlockEntity(pos), player,
                                player.getMainHandItem());
                    }
                    if (level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) {
                        broken++;
                    }
                }
            }
        }
    }

    private static void playSounds(ServerLevel level, Vec3 impact, float intensity) {
        float pitch = 0.8F + 0.3F * intensity;
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.4F, pitch);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.9F, 0.7F + 0.2F * intensity);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7F + 0.3F * intensity, 0.55F + 0.2F * intensity);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F + 0.4F * intensity, 0.9F);
    }

    private static void sendScreenShake(ServerLevel level, Vec3 impact, float intensity) {
        if (!Config.SCREEN_SHAKE.get()) {
            return;
        }
        float strength = (float) (Config.SHAKE_STRENGTH.get() * (0.4D + 0.6D * intensity));
        int duration = 10 + Mth.floor(intensity * 12.0F);
        PacketDistributor.sendToPlayersNear(level, null, impact.x, impact.y, impact.z, SHAKE_RANGE,
                new ShakePayload(impact.x, impact.y, impact.z, strength, duration));
    }
}
