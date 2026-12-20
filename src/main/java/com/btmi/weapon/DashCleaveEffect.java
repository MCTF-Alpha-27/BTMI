package com.btmi.weapon;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.btmi.BTMI;
import com.btmi.Config;
import com.btmi.belltower.skill.BellTowerSkillScheduler;
import com.btmi.entity.GroundCrack;
import com.btmi.entity.ProjectionShockwave;
import com.btmi.entity.QuakeWave;
import com.btmi.network.DashCleaveAnimPayload;
import com.btmi.network.ShakePayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class DashCleaveEffect {
    private static final int IMPACT_TICK = 11;
    private static final double VAULT_DISTANCE = 2.8D;
    private static final double VAULT_HEIGHT = 1.6D;
    private static final double HIT_RANGE = 4.6D;
    private static final double TAU = Math.PI * 2.0D;
    private static final float DAMAGE_MULTIPLIER = 2.6F;
    private static final float DAMAGE_FLAT = 7.0F;

    private static final double[] HEIGHT_KEYS = {
            0.0D, 0.03D, 0.18D, 0.68D, 1.12D, 1.42D, 1.60D, 1.42D, 1.02D, 0.56D, 0.16D, 0.0D
    };
    private static final double[] FORWARD_KEYS = {
            0.0D, 0.02D, 0.07D, 0.20D, 0.38D, 0.55D, 0.70D, 0.82D, 0.91D, 0.97D, 1.0D, 1.0D
    };

    private static final Map<UUID, Long> ACTIVE = new HashMap<>();

    private DashCleaveEffect() {
    }

    public static boolean suppressFallAnimation(ServerPlayer player) {
        Long until = ACTIVE.get(player.getUUID());
        if (until == null) {
            return false;
        }
        long now = player.level().getGameTime();
        if (now > until) {
            ACTIVE.remove(player.getUUID());
            return false;
        }
        return true;
    }

    public static void cast(ServerPlayerPatch executor) {
        if (executor == null) {
            return;
        }
        ServerPlayer player = executor.getOriginal();
        ServerLevel level = player.serverLevel();
        Vec3 start = player.position();
        Vec3 direction = flatDirection(player);
        player.resetFallDistance();
        ACTIVE.put(player.getUUID(), level.getGameTime() + 25L);

        BTMI.LOGGER.info("[dash_cleave] cast player={} animLoaded={} start=({}, {}, {})",
                player.getGameProfile().getName(),
                ModAnimations.DASH_CLEAVE != null,
                start.x, start.y, start.z);
        if (ModAnimations.DASH_CLEAVE != null) {
            try {
                var clip = ModAnimations.DASH_CLEAVE.get().getAnimationClip();
                BTMI.LOGGER.info("[dash_cleave] clipTime={} joints={}",
                        clip.getClipTime(), clip.getJointTransforms().size());
            } catch (Throwable t) {
                BTMI.LOGGER.error("[dash_cleave] clip load failed", t);
            }
        }
        executor.playAnimationSynchronized(ModAnimations.DASH_CLEAVE, 0.0F);
        PacketDistributor.sendToPlayer(player, new DashCleaveAnimPayload(false));

        level.playSound(null, start.x, start.y, start.z,
                SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 1.4F, 0.8F);
        level.playSound(null, start.x, start.y, start.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5F, 0.72F);

        BlockPos startGround = QuakeWave.findSurface(level, start.x, start.z, start.y);
        if (startGround != null) {
            BlockState startState = level.getBlockState(startGround);
            BlockParticleOption startDust = new BlockParticleOption(ParticleTypes.BLOCK, startState);
            for (int i = 0; i < 20; i++) {
                double angle = i * TAU / 20.0D;
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                level.sendParticles(startDust,
                        start.x + dirX * 0.85D, start.y + 0.06D, start.z + dirZ * 0.85D, 0,
                        dirX * 0.16D, 0.16D, dirZ * 0.16D, 1.0D);
            }
        }
        for (int i = 0; i < 20; i++) {
            double angle = i * TAU / 20.0D;
            level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                    start.x + Math.cos(angle) * 1.4D, start.y + 0.22D, start.z + Math.sin(angle) * 1.4D,
                    1, 0.0D, 0.08D, 0.0D, 0.01D);
        }
        level.addFreshEntity(new GroundCrack(level, start.add(0.0D, 0.02D, 0.0D), direction, 1.5F));

        for (int tick = 1; tick < IMPACT_TICK; tick++) {
            int step = tick;
            BellTowerSkillScheduler.later(player, tick, p -> vaultTick(p, start, direction, step));
        }
        BellTowerSkillScheduler.later(player, IMPACT_TICK, p -> impact(p, start, direction));
    }

    private static void vaultTick(ServerPlayer player, Vec3 start, Vec3 direction, int tick) {
        if (player.isRemoved() || !player.isAlive()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        double forward = VAULT_DISTANCE * FORWARD_KEYS[tick];
        double height = VAULT_HEIGHT * HEIGHT_KEYS[tick];
        double x = start.x + direction.x * forward;
        double z = start.z + direction.z * forward;
        double y = start.y + height;
        AABB box = player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ());
        if (level.noCollision(player, box)) {
            player.teleportTo(x, y, z);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
        } else {
            AABB lifted = player.getBoundingBox().move(0.0D, y - player.getY(), 0.0D);
            if (level.noCollision(player, lifted)) {
                player.teleportTo(player.getX(), y, player.getZ());
                player.setDeltaMovement(Vec3.ZERO);
                player.resetFallDistance();
            }
        }

        level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                player.getX(), player.getY() + 0.5D, player.getZ(),
                6, 0.25D, 0.25D, 0.25D, 0.02D);
        level.sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.0D, player.getZ(),
                2, 0.12D, 0.25D, 0.12D, 0.01D);
        if (level.random.nextInt(2) == 0) {
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    1, 0.15D, 0.15D, 0.15D, 0.0D);
        }
        if (tick == 3) {
            level.addFreshEntity(new ProjectionShockwave(level,
                    new Vec3(player.getX(), start.y + 0.05D, player.getZ()), 3.4F, true));
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), start.y + 0.15D, player.getZ(), 16, 0.3D, 0.1D, 0.3D, 0.12D);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_2, SoundSource.PLAYERS, 1.2F, 0.95F);
        }
    }

    private static void impact(ServerPlayer player, Vec3 start, Vec3 direction) {
        if (player.isRemoved() || !player.isAlive()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        double landX = player.getX();
        double landZ = player.getZ();
        double groundY = findGround(level, landX, landZ, player.getY() + 2.0D, start.y);
        AABB box = player.getBoundingBox().move(0.0D, groundY - player.getY(), 0.0D);
        if (level.noCollision(player, box)) {
            player.teleportTo(landX, groundY, landZ);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) {
            patch.setAirborneState(false);
        }

        Vec3 center = player.position();
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * DAMAGE_MULTIPLIER + DAMAGE_FLAT;
        int hits = 0;

        AABB area = new AABB(center.x - HIT_RANGE, center.y - 2.0D, center.z - HIT_RANGE,
                center.x + HIT_RANGE, center.y + 3.0D, center.z + HIT_RANGE);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == player || !target.isAlive() || target.isSpectator()) {
                continue;
            }
            if (target instanceof Player other && other.isCreative()) {
                continue;
            }
            if (target instanceof TamableAnimal pet && pet.isOwnedBy(player)) {
                continue;
            }
            if (player.isAlliedTo(target)) {
                continue;
            }
            Vec3 offset = target.position().subtract(center);
            double horizontal = Math.sqrt(offset.x * offset.x + offset.z * offset.z);
            if (horizontal > HIT_RANGE + target.getBbWidth() * 0.5D) {
                continue;
            }
            if (horizontal > 1.0D) {
                Vec3 flat = new Vec3(offset.x, 0.0D, offset.z).normalize();
                if (flat.dot(direction) < 0.15D) {
                    continue;
                }
            }
            target.hurt(player.damageSources().playerAttack(player), damage);
            Vec3 push = new Vec3(offset.x, 0.0D, offset.z);
            if (push.lengthSqr() < 1.0E-4D) {
                push = direction;
            } else {
                push = push.normalize();
            }
            target.push(direction.x * 1.15D + push.x * 0.35D, 0.68D, direction.z * 1.15D + push.z * 0.35D);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2), player);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 70, 1), player);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0), player);
            hits++;
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                    target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(),
                    12, 0.35D, 0.45D, 0.35D, 0.15D);
            level.sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                    18, 0.4D, 0.4D, 0.4D, 0.25D);
        }

        BTMI.LOGGER.info("[dash_cleave] impact center=({}, {}, {}) hits={}",
                center.x, center.y, center.z, hits);

        if (hits > 0) {
            player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }

        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2.2F, 0.58F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.25F, 0.62F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.7F, 0.55F);

        level.addFreshEntity(new QuakeWave(level, center, 6.5F, 0.56F, direction));

        for (int i = 0; i < 5; i++) {
            double angle = (i - 2) * 0.34D;
            Vec3 crackDir = new Vec3(
                    direction.x * Math.cos(angle) - direction.z * Math.sin(angle),
                    0.0D,
                    direction.x * Math.sin(angle) + direction.z * Math.cos(angle));
            level.addFreshEntity(new GroundCrack(level, center.add(0.0D, 0.02D, 0.0D), crackDir, 4.6F));
        }

        double baseAngle = Math.atan2(direction.z, direction.x);
        BlockPos groundPos = QuakeWave.findSurface(level, center.x, center.z, center.y);
        if (groundPos != null) {
            BlockState groundState = level.getBlockState(groundPos);
            BlockParticleOption groundDust = new BlockParticleOption(ParticleTypes.BLOCK, groundState);
            for (int i = 0; i < 48; i++) {
                double angle = baseAngle + (level.random.nextDouble() - 0.5D) * Math.PI;
                double radius = 0.3D + level.random.nextDouble() * 1.1D;
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                double out = 0.15D + level.random.nextDouble() * 0.22D;
                level.sendParticles(groundDust,
                        center.x + dirX * radius, center.y + 0.1D + level.random.nextDouble() * 0.25D,
                        center.z + dirZ * radius, 0,
                        dirX * out, 0.22D + level.random.nextDouble() * 0.28D, dirZ * out, 1.0D);
            }
            for (int i = 0; i < 36; i++) {
                double angle = baseAngle + (level.random.nextDouble() - 0.5D) * Math.PI;
                double radius = 1.0D + level.random.nextDouble() * 2.6D;
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                level.sendParticles(groundDust,
                        center.x + dirX * radius, center.y + 0.12D, center.z + dirZ * radius, 0,
                        dirX * 0.12D, 0.16D + level.random.nextDouble() * 0.18D, dirZ * 0.12D, 1.0D);
            }
        }

        for (int i = 0; i < 18; i++) {
            double angle = baseAngle + ((i + 0.5D) / 18.0D - 0.5D) * Math.PI;
            double radius = 1.6D + level.random.nextDouble() * 0.8D;
            level.sendParticles(ParticleTypes.CLOUD,
                    center.x + Math.cos(angle) * radius, center.y + 0.12D,
                    center.z + Math.sin(angle) * radius, 0, 0.0D, 0.03D, 0.0D, 1.0D);
        }
        for (int i = 0; i < 16; i++) {
            double angle = baseAngle + ((i + 0.5D) / 16.0D - 0.5D) * Math.PI;
            level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                    center.x + Math.cos(angle) * 1.4D, center.y + 0.25D,
                    center.z + Math.sin(angle) * 1.4D, 1, 0.02D, 0.15D, 0.02D, 0.02D);
        }

        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.35D, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);

        shake(level, center, 2.0F + Math.min(0.5F, hits * 0.08F), 16);
    }

    private static Vec3 flatDirection(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            float yaw = player.getYRot() * ((float) Math.PI / 180.0F);
            flat = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        }
        return flat.normalize();
    }

    private static double findGround(ServerLevel level, double x, double z, double fromY, double fallback) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double y = fromY; y > fallback - 8.0D; y -= 0.2D) {
            pos.set(x, y, z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return Math.floor(y) + 1.0D;
            }
        }
        return fallback;
    }

    private static void shake(ServerLevel level, Vec3 center, float scale, int duration) {
        if (!Config.SCREEN_SHAKE.get()) {
            return;
        }
        float strength = (float) (Config.SHAKE_STRENGTH.get() * scale);
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 24.0D,
                new ShakePayload(center.x, center.y, center.z, strength, duration));
    }
}
