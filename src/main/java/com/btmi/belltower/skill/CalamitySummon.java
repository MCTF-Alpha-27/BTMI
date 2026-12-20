package com.btmi.belltower.skill;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.btmi.BTMI;
import com.btmi.Config;
import com.btmi.entity.CalamityWave;
import com.btmi.entity.GroundCrack;
import com.btmi.entity.QuakeWave;
import com.btmi.network.ShakePayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CalamitySummon {
    private static final double TAU = Math.PI * 2.0D;
    private static final int SCAN_RADIUS = 36;
    private static final int SCAN_STEP = 3;

    public enum Kind {
        TSUNAMI("tsunami"),
        AVALANCHE("avalanche"),
        LANDSLIDE("landslide"),
        SANDSTORM("sandstorm"),
        THUNDERSTORM("thunderstorm");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public String nameKey() {
            return "message.btmi.calamity." + this.id;
        }
    }

    private static final class Scan {
        private int waterCount;
        private double waterX;
        private double waterY;
        private double waterZ;
        private double nearestWater = Double.MAX_VALUE;
        private Vec3 nearestWaterPoint;
        private int snowCount;
        private double snowMaxY = Double.NEGATIVE_INFINITY;
        private double snowScore = Double.NEGATIVE_INFINITY;
        private Vec3 snowSource;
        private int mountainCount;
        private double mountainMaxY = Double.NEGATIVE_INFINITY;
        private double mountainScore = Double.NEGATIVE_INFINITY;
        private Vec3 mountainSource;
        private int sandCount;
    }

    private static final class WaveState {
        private final Kind kind;
        private final Vec3 start;
        private final Vec3 end;
        private final Vec3 direction;
        private final double halfWidth;
        private final double height;
        private final int duration;
        private final double minY;
        private final double maxY;
        private final Set<UUID> hit = new HashSet<>();
        private final Set<Long> erodedColumns = new HashSet<>();
        private CalamityWave visual;
        private int brokenBlocks;
        private int fallingBlocks;

        private WaveState(Kind kind, Vec3 start, Vec3 end, Vec3 direction,
                          double halfWidth, double height, int duration, ServerPlayer player) {
            this.kind = kind;
            this.start = start;
            this.end = end;
            this.direction = direction;
            this.halfWidth = halfWidth;
            this.height = height;
            this.duration = duration;
            this.minY = Math.min(Math.min(start.y, end.y), player.getY());
            this.maxY = Math.max(Math.max(start.y, end.y), player.getY());
        }
    }

    private CalamitySummon() {
    }

    public static void summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Scan scan = scan(level, player);
        Kind kind = choose(player, scan);
        BTMI.LOGGER.info("[calamity] player={} kind={} water={} snow={} mountain={} sand={}",
                player.getGameProfile().getName(), kind.id(), scan.waterCount, scan.snowCount,
                scan.mountainCount, scan.sandCount);
        player.displayClientMessage(Component.translatable(kind.nameKey())
                .withStyle(ChatFormatting.DARK_RED), true);
        switch (kind) {
            case TSUNAMI -> startTsunami(player, scan);
            case AVALANCHE -> startAvalanche(player, scan);
            case LANDSLIDE -> startLandslide(player, scan);
            case SANDSTORM -> startSandstorm(player);
            case THUNDERSTORM -> startThunderstorm(player);
        }
    }

    private static Scan scan(ServerLevel level, ServerPlayer player) {
        Scan scan = new Scan();
        BlockPos origin = player.blockPosition();
        double baseY = player.getY();
        for (int ox = -SCAN_RADIUS; ox <= SCAN_RADIUS; ox += SCAN_STEP) {
            for (int oz = -SCAN_RADIUS; oz <= SCAN_RADIUS; oz += SCAN_STEP) {
                int bx = origin.getX() + ox;
                int bz = origin.getZ() + oz;
                double dx = bx + 0.5D - player.getX();
                double dz = bz + 0.5D - player.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > SCAN_RADIUS + 0.5D) {
                    continue;
                }
                int topY = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                if (topY < level.getMinBuildHeight()) {
                    continue;
                }
                BlockPos topPos = new BlockPos(bx, topY, bz);
                BlockState topState = level.getBlockState(topPos);
                boolean water = topState.getFluidState().is(FluidTags.WATER);
                BlockState groundState = topState;
                BlockPos groundPos = topPos;
                int groundY = topY;
                if (!water && !isSnow(topState) && !topState.isSolidRender(level, topPos)) {
                    BlockPos belowPos = topPos.below();
                    BlockState below = level.getBlockState(belowPos);
                    if (!below.isAir()) {
                        groundState = below;
                        groundPos = belowPos;
                        groundY = topY - 1;
                    }
                }
                double surfaceY = groundY + 1.0D;
                if (water) {
                    double waterY = topY + 1.0D;
                    if (waterY >= baseY - 16.0D && waterY <= baseY + 8.0D) {
                        scan.waterCount++;
                        scan.waterX += bx + 0.5D;
                        scan.waterY += waterY;
                        scan.waterZ += bz + 0.5D;
                        if (dist < scan.nearestWater) {
                            scan.nearestWater = dist;
                            scan.nearestWaterPoint = new Vec3(bx + 0.5D, waterY, bz + 0.5D);
                        }
                    }
                    continue;
                }
                if (topState.is(BlockTags.LEAVES) || topState.is(BlockTags.LOGS)) {
                    continue;
                }
                if (isSnow(topState) || isSnow(groundState)) {
                    if (surfaceY >= baseY + 4.0D) {
                        scan.snowCount++;
                        if (surfaceY > scan.snowMaxY) {
                            scan.snowMaxY = surfaceY;
                        }
                        double score = (surfaceY - baseY) - dist * 0.12D;
                        if (scan.snowSource == null || score > scan.snowScore) {
                            scan.snowScore = score;
                            scan.snowSource = new Vec3(groundPos.getX() + 0.5D, surfaceY, groundPos.getZ() + 0.5D);
                        }
                    }
                    continue;
                }
                if (groundState.isSolidRender(level, groundPos)) {
                    if (surfaceY >= baseY + 4.5D) {
                        scan.mountainCount++;
                        if (surfaceY > scan.mountainMaxY) {
                            scan.mountainMaxY = surfaceY;
                        }
                        double score = (surfaceY - baseY) - dist * 0.12D;
                        if (scan.mountainSource == null || score > scan.mountainScore) {
                            scan.mountainScore = score;
                            scan.mountainSource = new Vec3(groundPos.getX() + 0.5D, surfaceY, groundPos.getZ() + 0.5D);
                        }
                    }
                    if (isSand(groundState) || isSand(topState)) {
                        scan.sandCount++;
                    }
                }
            }
        }
        return scan;
    }

    private static Kind choose(ServerPlayer player, Scan scan) {
        double baseY = player.getY();
        double avgWaterY = scan.waterCount == 0 ? baseY : scan.waterY / scan.waterCount;
        boolean hasSea = scan.waterCount >= 10 && scan.nearestWater <= 26.0D
                && Math.abs(avgWaterY - baseY) <= 14.0D;
        if (hasSea) {
            return Kind.TSUNAMI;
        }
        if (scan.snowCount >= 5 && scan.snowMaxY >= baseY + 5.0D && scan.snowSource != null) {
            return Kind.AVALANCHE;
        }
        if (scan.mountainCount >= 6 && scan.mountainMaxY >= baseY + 5.0D && scan.mountainSource != null) {
            return Kind.LANDSLIDE;
        }
        if (scan.sandCount >= 35 && scan.waterCount < 6 && scan.mountainCount < 6) {
            return Kind.SANDSTORM;
        }
        return Kind.THUNDERSTORM;
    }

    private static boolean isSnow(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE);
    }

    private static boolean isSand(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.SMOOTH_SANDSTONE) || state.is(Blocks.CUT_SANDSTONE)
                || state.is(Blocks.SMOOTH_RED_SANDSTONE) || state.is(Blocks.CUT_RED_SANDSTONE);
    }

    private static double terrainY(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mth.floor(x), Mth.floor(z));
    }

    private static Vec3 flatLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        return flat.normalize();
    }

    private static Vec3 flatDirection(Vec3 from, Vec3 to, Vec3 fallback) {
        Vec3 flat = new Vec3(to.x - from.x, 0.0D, to.z - from.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            return fallback;
        }
        return flat.normalize();
    }

    private static void startTsunami(ServerPlayer player, Scan scan) {
        ServerLevel level = player.serverLevel();
        Vec3 sea = new Vec3(scan.waterX / scan.waterCount, scan.waterY / scan.waterCount, scan.waterZ / scan.waterCount);
        Vec3 toPlayer = new Vec3(player.getX() - sea.x, 0.0D, player.getZ() - sea.z);
        if (toPlayer.lengthSqr() < 4.0D && scan.nearestWaterPoint != null) {
            toPlayer = new Vec3(player.getX() - scan.nearestWaterPoint.x, 0.0D,
                    player.getZ() - scan.nearestWaterPoint.z);
        }
        if (toPlayer.lengthSqr() < 1.0D) {
            toPlayer = flatLook(player);
        }
        Vec3 dir = toPlayer.normalize();
        double seaDist = new Vec3(player.getX() - sea.x, 0.0D, player.getZ() - sea.z).length();
        double back = Mth.clamp(seaDist * 0.85D, 8.0D, 18.0D);
        Vec3 start = new Vec3(player.getX() - dir.x * back, player.getY(), player.getZ() - dir.z * back);
        Vec3 end = new Vec3(player.getX() + dir.x * 24.0D, player.getY(), player.getZ() + dir.z * 24.0D);
        level.playSound(null, start.x, start.y, start.z,
                SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.8F, 0.75F);
        level.playSound(null, start.x, start.y, start.z,
                SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.6F, 0.6F);
        startWave(player, Kind.TSUNAMI, start, end, 11.0D, 6.2D, 0.9D);
    }

    private static void startAvalanche(ServerPlayer player, Scan scan) {
        ServerLevel level = player.serverLevel();
        Vec3 source = scan.snowSource;
        Vec3 dir = flatDirection(source, player.position(), flatLook(player));
        Vec3 start = new Vec3(source.x, source.y, source.z);
        Vec3 end = new Vec3(player.getX() + dir.x * 12.0D, player.getY(), player.getZ() + dir.z * 12.0D);
        level.playSound(null, source.x, source.y, source.z,
                SoundEvents.SNOW_FALL, SoundSource.PLAYERS, 1.8F, 0.65F);
        level.playSound(null, source.x, source.y, source.z,
                SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.2F, 0.55F);
        startWave(player, Kind.AVALANCHE, start, end, 9.5D, 5.6D, 0.9D);
    }

    private static void startLandslide(ServerPlayer player, Scan scan) {
        ServerLevel level = player.serverLevel();
        Vec3 source = scan.mountainSource;
        Vec3 dir = flatDirection(source, player.position(), flatLook(player));
        Vec3 start = new Vec3(source.x, source.y, source.z);
        Vec3 end = new Vec3(player.getX() + dir.x * 11.0D, player.getY(), player.getZ() + dir.z * 11.0D);
        level.playSound(null, source.x, source.y, source.z,
                SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.8F, 0.6F);
        level.playSound(null, source.x, source.y, source.z,
                SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.3F, 0.5F);
        startWave(player, Kind.LANDSLIDE, start, end, 8.5D, 4.8D, 0.85D);
    }

    private static void startSandstorm(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 dir = flatLook(player);
        Vec3 start = new Vec3(player.getX() - dir.x * 5.0D, player.getY(), player.getZ() - dir.z * 5.0D);
        Vec3 end = new Vec3(player.getX() + dir.x * 20.0D, player.getY(), player.getZ() + dir.z * 20.0D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREEZE_IDLE_GROUND, SoundSource.PLAYERS, 1.6F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.4F, 0.55F);
        startWave(player, Kind.SANDSTORM, start, end, 11.0D, 8.0D, 0.8D);
    }

    private static void startWave(ServerPlayer player, Kind kind, Vec3 start, Vec3 end,
                                  double halfWidth, double height, double speed) {
        Vec3 flat = new Vec3(end.x - start.x, 0.0D, end.z - start.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            flat = flatLook(player);
        }
        double distance = flat.length();
        Vec3 direction = flat.normalize();
        int duration = Mth.clamp((int) Math.ceil(distance / speed), 8, 60);
        WaveState state = new WaveState(kind, start, end, direction, halfWidth, height, duration, player);
        ServerLevel level = player.serverLevel();
        Vec3 visualPos = new Vec3(start.x, terrainY(level, start.x, start.z), start.z);
        CalamityWave visual = new CalamityWave(level, kind.ordinal(), visualPos, direction,
                (float) halfWidth, (float) height);
        level.addFreshEntity(visual);
        state.visual = visual;
        for (int tick = 0; tick <= duration; tick++) {
            int step = tick;
            BellTowerSkillScheduler.later(player, tick, p -> waveTick(p, state, step));
        }
        int finish = duration + 1;
        BellTowerSkillScheduler.later(player, finish, p -> finishWave(p, state));
    }

    private static void waveTick(ServerPlayer player, WaveState state, int tick) {
        ServerLevel level = player.serverLevel();
        double progress = state.duration <= 0 ? 1.0D : Mth.clamp(tick / (double) state.duration, 0.0D, 1.0D);
        double fx = Mth.lerp(progress, state.start.x, state.end.x);
        double fz = Mth.lerp(progress, state.start.z, state.end.z);
        double frontGround = terrainY(level, fx, fz);
        double width = state.halfWidth * (0.65D + 0.35D * progress);
        double height = state.height * (0.55D + 0.45D * Math.sin(Math.min(1.0D, progress) * Math.PI));
        if (height < 0.8D) {
            height = 0.8D;
        }
        double perpX = -state.direction.z;
        double perpZ = state.direction.x;

        if (state.visual != null) {
            state.visual.updateWave(fx, frontGround, fz, (float) width, (float) height, (float) progress);
        }
        switch (state.kind) {
            case TSUNAMI -> tsunamiTerrain(level, state, fx, fz, width, height, perpX, perpZ);
            case AVALANCHE -> avalancheTerrain(level, state, fx, fz, progress, width, height, perpX, perpZ);
            case LANDSLIDE -> landslideTerrain(level, state, fx, fz, progress, width, height, perpX, perpZ);
            case SANDSTORM -> sandstormTerrain(level, state, fx, fz, width);
            default -> {
            }
        }

        double hitRange = width + 1.6D;
        AABB area = new AABB(fx - hitRange, state.minY - 6.0D, fz - hitRange,
                fx + hitRange, state.maxY + height + 8.0D, fz + hitRange);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> validTarget(player, entity))) {
            if (state.hit.contains(target.getUUID())) {
                continue;
            }
            Vec3 offset = target.position().subtract(fx, target.getY(), fz);
            double along = offset.x * state.direction.x + offset.z * state.direction.z;
            double perpendicular = Math.abs(offset.x * perpX + offset.z * perpZ);
            boolean inWave;
            if (state.kind == Kind.SANDSTORM) {
                inWave = perpendicular <= width + target.getBbWidth() * 0.5D
                        && Math.abs(along) <= width + target.getBbWidth() * 0.5D;
            } else {
                inWave = Math.abs(along) <= 1.8D + target.getBbWidth() * 0.5D
                        && perpendicular <= width + target.getBbWidth() * 0.5D
                        && target.getY() >= frontGround - 4.0D
                        && target.getY() <= frontGround + height + 4.0D;
            }
            if (!inWave) {
                continue;
            }
            state.hit.add(target.getUUID());
            hitByWave(player, level, state.kind, target, state.direction, fx, fz);
        }

        if (tick % 4 == 0) {
            float scale = switch (state.kind) {
                case TSUNAMI -> 1.2F;
                case AVALANCHE -> 1.05F;
                case LANDSLIDE -> 1.35F;
                default -> 0.75F;
            };
            shake(level, new Vec3(fx, frontGround + 1.0D, fz), scale, 8);
        }
        if (tick % 5 == 0) {
            SoundSource source = SoundSource.PLAYERS;
            switch (state.kind) {
                case TSUNAMI -> level.playSound(null, fx, frontGround, fz,
                        SoundEvents.GENERIC_SPLASH, source, 1.2F, 0.6F);
                case AVALANCHE -> level.playSound(null, fx, frontGround, fz,
                        SoundEvents.SNOW_BREAK, source, 1.1F, 0.55F);
                case LANDSLIDE -> level.playSound(null, fx, frontGround, fz,
                        SoundEvents.GRAVEL_BREAK, source, 1.0F, 0.5F);
                case SANDSTORM -> level.playSound(null, fx, frontGround, fz,
                        SoundEvents.BREEZE_IDLE_GROUND, source, 0.9F, 0.65F);
                default -> {
                }
            }
        }
    }

    private static long packColumn(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static BlockPos surfaceBlock(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        if (y < level.getMinBuildHeight()) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    private static boolean isSnowIce(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE);
    }

    private static boolean isLooseTerrain(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.CLAY) || state.is(Blocks.MUD);
    }

    private static boolean isRockOrSoil(BlockState state) {
        return isLooseTerrain(state) || isSnowIce(state) || state.is(Blocks.STONE) || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE) || state.is(Blocks.TUFF)
                || state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.CALCITE) || state.is(Blocks.TERRACOTTA) || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.BASALT) || state.is(Blocks.SMOOTH_BASALT) || state.is(Blocks.BLACKSTONE);
    }

    private static boolean isTsunamiSolid(BlockState state) {
        return isLooseTerrain(state) || isSnowIce(state) || state.is(BlockTags.LOGS)
                || state.is(BlockTags.PLANKS) || state.is(BlockTags.LEAVES);
    }

    private static boolean isSandstormErodible(BlockState state) {
        return isLooseTerrain(state) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.SMOOTH_SANDSTONE) || state.is(Blocks.CUT_SANDSTONE)
                || state.is(Blocks.SMOOTH_RED_SANDSTONE) || state.is(Blocks.CUT_RED_SANDSTONE);
    }

    private static boolean isFragileBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
            return false;
        }
        float speed = state.getDestroySpeed(level, pos);
        if (speed < 0.0F) {
            return false;
        }
        if (isSnowIce(state) || state.is(BlockTags.LEAVES)) {
            return true;
        }
        return !state.isSolidRender(level, pos) && speed <= 0.8F;
    }

    private static void destroyBlock(ServerLevel level, WaveState state, BlockPos pos, BlockState oldState,
                                     boolean debris, double vx, double vy, double vz, float chance,
                                     int fallingLimit) {
        if (oldState.isAir() || oldState.hasBlockEntity() || !oldState.getFluidState().isEmpty()) {
            return;
        }
        if (oldState.getDestroySpeed(level, pos) < 0.0F
                || oldState.getBlock().getExplosionResistance() >= 1200.0F) {
            return;
        }
        boolean spawn = debris && level.random.nextFloat() <= chance && state.fallingBlocks < fallingLimit;
        if (spawn) {
            FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, oldState);
            falling.disableDrop();
            falling.setDeltaMovement(vx, vy, vz);
            state.fallingBlocks++;
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        state.brokenBlocks++;
    }

    private static void placeTsunamiWater(ServerLevel level, WaveState state, int bx, int bz,
                                           double s, double trailWidth, double height) {
        BlockPos top = surfaceBlock(level, bx, bz);
        if (top == null) {
            return;
        }
        BlockState topState = level.getBlockState(top);
        if (!topState.getFluidState().isEmpty() || !topState.isSolidRender(level, top)
                || (!isLooseTerrain(topState) && !isRockOrSoil(topState))
                || topState.hasBlockEntity()) {
            return;
        }
        BlockPos waterPos = top.above();
        BlockState current = level.getBlockState(waterPos);
        if (!current.isAir() && !current.canBeReplaced()) {
            return;
        }
        level.setBlock(waterPos, Blocks.WATER.defaultBlockState(), 3);
        CalamityWaterCleanup.schedule(level, waterPos, 55);
        boolean upperPlaced = false;
        if (height > 2.2D && Math.abs(s) < trailWidth * 0.74D && level.random.nextFloat() < 0.55F) {
            BlockPos upper = waterPos.above();
            if (level.getBlockState(upper).isAir()) {
                level.setBlock(upper, Blocks.WATER.defaultBlockState(), 3);
                CalamityWaterCleanup.schedule(level, upper, 48);
                upperPlaced = true;
            }
        }
        if (upperPlaced && height > 4.2D && Math.abs(s) < trailWidth * 0.45D
                && level.random.nextFloat() < 0.4F) {
            BlockPos upperTop = waterPos.above(2);
            if (level.getBlockState(upperTop).isAir()) {
                level.setBlock(upperTop, Blocks.WATER.defaultBlockState(), 3);
                CalamityWaterCleanup.schedule(level, upperTop, 42);
            }
        }
    }

    private static void placeSnowLayer(ServerLevel level, int bx, int bz) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
        if (y < level.getMinBuildHeight()) {
            return;
        }
        BlockPos currentPos = new BlockPos(bx, y, bz);
        BlockState current = level.getBlockState(currentPos);
        if (current.is(Blocks.SNOW)) {
            int layers = current.getValue(SnowLayerBlock.LAYERS);
            if (layers < 6) {
                level.setBlock(currentPos, current.setValue(SnowLayerBlock.LAYERS, layers + 1), 3);
            }
            return;
        }
        if (!current.isSolidRender(level, currentPos) || current.hasBlockEntity()
                || !current.getFluidState().isEmpty()) {
            return;
        }
        BlockPos placePos = currentPos.above();
        BlockState above = level.getBlockState(placePos);
        if (!above.isAir() && !above.canBeReplaced()) {
            return;
        }
        int layers = 1 + level.random.nextInt(3);
        level.setBlock(placePos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers), 3);
    }

    private static void tsunamiTerrain(ServerLevel level, WaveState state, double fx, double fz,
                                       double width, double height, double perpX, double perpZ) {
        double dirX = state.direction.x;
        double dirZ = state.direction.z;
        int samples = Math.max(9, (int) Math.ceil(width * 2.0D / 1.05D));
        for (int k = 0; k <= samples; k++) {
            double s = -width + 2.0D * width * k / samples;
            for (int row = 0; row < 3; row++) {
                double d = row * 0.85D;
                int bx = Mth.floor(fx + perpX * s + dirX * d);
                int bz = Mth.floor(fz + perpZ * s + dirZ * d);
                long key = packColumn(bx, bz);
                if (state.erodedColumns.contains(key)) {
                    continue;
                }
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockState topState = level.getBlockState(top);
                if (!topState.getFluidState().isEmpty()) {
                    continue;
                }
                if (!isFragileBlock(level, top, topState) && !isTsunamiSolid(topState)) {
                    continue;
                }
                state.erodedColumns.add(key);
                BlockPos cursor = top;
                for (int depth = 0; depth < 3 && state.brokenBlocks < 1400; depth++) {
                    BlockState cur = level.getBlockState(cursor);
                    if (cur.isAir() || !cur.getFluidState().isEmpty()) {
                        cursor = cursor.below();
                        continue;
                    }
                    boolean fragile = isFragileBlock(level, cursor, cur);
                    if (!fragile && !isTsunamiSolid(cur)) {
                        break;
                    }
                    boolean debris = !fragile && !(cur.getBlock() instanceof SnowLayerBlock)
                            && cur.isSolidRender(level, cursor);
                    destroyBlock(level, state, cursor, cur, debris,
                            dirX * (0.38D + level.random.nextDouble() * 0.28D)
                                    + (level.random.nextDouble() - 0.5D) * 0.2D,
                            0.22D + level.random.nextDouble() * 0.32D,
                            dirZ * (0.38D + level.random.nextDouble() * 0.28D)
                                    + (level.random.nextDouble() - 0.5D) * 0.2D,
                            debris ? 0.5F : 0.0F, 180);
                    cursor = cursor.below();
                }
            }
        }
        double trailWidth = width * 0.9D;
        int waterSamples = Math.max(7, (int) Math.ceil(trailWidth * 2.0D / 1.6D));
        for (int k = 0; k <= waterSamples; k++) {
            double s = -trailWidth + 2.0D * trailWidth * k / waterSamples;
            double d = -(1.4D + level.random.nextDouble() * 1.8D);
            int bx = Mth.floor(fx + perpX * s + dirX * d);
            int bz = Mth.floor(fz + perpZ * s + dirZ * d);
            placeTsunamiWater(level, state, bx, bz, s, trailWidth, height);
        }
    }

    private static void avalancheTerrain(ServerLevel level, WaveState state, double fx, double fz,
                                         double progress, double width, double height,
                                         double perpX, double perpZ) {
        double dirX = state.direction.x;
        double dirZ = state.direction.z;
        if (progress < 0.85D && state.brokenBlocks < 680) {
            for (int tries = 0; tries < 14; tries++) {
                double angle = level.random.nextDouble() * TAU;
                double radius = Math.sqrt(level.random.nextDouble()) * width;
                int bx = Mth.floor(state.start.x + Math.cos(angle) * radius);
                int bz = Mth.floor(state.start.z + Math.sin(angle) * radius);
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockPos cursor = top;
                for (int depth = 0; depth < 3 && state.brokenBlocks < 680; depth++) {
                    BlockState cur = level.getBlockState(cursor);
                    if (cur.isAir()) {
                        cursor = cursor.below();
                        continue;
                    }
                    boolean snow = isSnowIce(cur);
                    if (!snow && !isLooseTerrain(cur)) {
                        break;
                    }
                    boolean full = !(cur.getBlock() instanceof SnowLayerBlock);
                    destroyBlock(level, state, cursor, cur, full,
                            dirX * (0.35D + level.random.nextDouble() * 0.4D)
                                    + (level.random.nextDouble() - 0.5D) * 0.25D,
                            0.26D + level.random.nextDouble() * 0.38D,
                            dirZ * (0.35D + level.random.nextDouble() * 0.4D)
                                    + (level.random.nextDouble() - 0.5D) * 0.25D,
                            full ? 1.0F : 0.0F, 210);
                    cursor = cursor.below();
                }
            }
        }
        int samples = Math.max(9, (int) Math.ceil(width * 2.0D / 1.0D));
        for (int k = 0; k <= samples; k++) {
            double s = -width + 2.0D * width * k / samples;
            for (int row = 0; row < 3; row++) {
                double d = row * 0.85D;
                int bx = Mth.floor(fx + perpX * s + dirX * d);
                int bz = Mth.floor(fz + perpZ * s + dirZ * d);
                long key = packColumn(bx, bz);
                if (state.erodedColumns.contains(key)) {
                    continue;
                }
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockState topState = level.getBlockState(top);
                if (!isFragileBlock(level, top, topState) && !isSnowIce(topState)
                        && !isLooseTerrain(topState)) {
                    continue;
                }
                state.erodedColumns.add(key);
                BlockPos cursor = top;
                for (int depth = 0; depth < 2 && state.brokenBlocks < 740; depth++) {
                    BlockState cur = level.getBlockState(cursor);
                    if (cur.isAir()) {
                        cursor = cursor.below();
                        continue;
                    }
                    boolean fragile = isFragileBlock(level, cursor, cur);
                    if (!fragile && !isSnowIce(cur) && !isLooseTerrain(cur)) {
                        break;
                    }
                    boolean full = !fragile && !(cur.getBlock() instanceof SnowLayerBlock)
                            && cur.isSolidRender(level, cursor);
                    destroyBlock(level, state, cursor, cur, full,
                            dirX * (0.4D + level.random.nextDouble() * 0.35D)
                                    + (level.random.nextDouble() - 0.5D) * 0.25D,
                            0.26D + level.random.nextDouble() * 0.36D,
                            dirZ * (0.4D + level.random.nextDouble() * 0.35D)
                                    + (level.random.nextDouble() - 0.5D) * 0.25D,
                            full ? 0.95F : 0.0F, 210);
                    cursor = cursor.below();
                }
            }
        }
        int trailSamples = Math.max(6, (int) Math.ceil(width * 1.9D / 1.15D));
        for (int k = 0; k <= trailSamples; k++) {
            double s = -width * 0.95D + 1.9D * width * k / trailSamples;
            for (int row = 0; row < 2; row++) {
                double d = -(1.2D + row * 1.2D + level.random.nextDouble() * 0.9D);
                int bx = Mth.floor(fx + perpX * s + dirX * d);
                int bz = Mth.floor(fz + perpZ * s + dirZ * d);
                if (level.random.nextFloat() < 0.6F) {
                    placeSnowLayer(level, bx, bz);
                }
            }
        }
    }

    private static void landslideTerrain(ServerLevel level, WaveState state, double fx, double fz,
                                         double progress, double width, double height,
                                         double perpX, double perpZ) {
        double dirX = state.direction.x;
        double dirZ = state.direction.z;
        if (progress < 0.9D && state.brokenBlocks < 820) {
            for (int tries = 0; tries < 10; tries++) {
                double angle = level.random.nextDouble() * TAU;
                double radius = Math.sqrt(level.random.nextDouble()) * width;
                int bx = Mth.floor(state.start.x + Math.cos(angle) * radius);
                int bz = Mth.floor(state.start.z + Math.sin(angle) * radius);
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockPos cursor = top;
                for (int depth = 0; depth < 4 && state.brokenBlocks < 820; depth++) {
                    BlockState cur = level.getBlockState(cursor);
                    if (cur.isAir()) {
                        cursor = cursor.below();
                        continue;
                    }
                    if (!isRockOrSoil(cur) || !cur.getFluidState().isEmpty() || cur.hasBlockEntity()) {
                        break;
                    }
                    boolean fragile = isFragileBlock(level, cursor, cur);
                    boolean full = !fragile && !(cur.getBlock() instanceof SnowLayerBlock)
                            && cur.isSolidRender(level, cursor);
                    destroyBlock(level, state, cursor, cur, full,
                            dirX * (0.45D + level.random.nextDouble() * 0.5D)
                                    + (level.random.nextDouble() - 0.5D) * 0.35D,
                            0.3D + level.random.nextDouble() * 0.5D,
                            dirZ * (0.45D + level.random.nextDouble() * 0.5D)
                                    + (level.random.nextDouble() - 0.5D) * 0.35D,
                            full ? 0.9F : 0.0F, 250);
                    cursor = cursor.below();
                }
            }
        }
        int samples = Math.max(9, (int) Math.ceil(width * 2.0D / 1.0D));
        for (int k = 0; k <= samples; k++) {
            double s = -width + 2.0D * width * k / samples;
            for (int row = 0; row < 3; row++) {
                double d = row * 0.85D;
                int bx = Mth.floor(fx + perpX * s + dirX * d);
                int bz = Mth.floor(fz + perpZ * s + dirZ * d);
                long key = packColumn(bx, bz);
                if (state.erodedColumns.contains(key)) {
                    continue;
                }
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockState topState = level.getBlockState(top);
                boolean fragileTop = isFragileBlock(level, top, topState);
                boolean rockTop = isRockOrSoil(topState) && topState.isSolidRender(level, top);
                if (!fragileTop && !rockTop) {
                    continue;
                }
                state.erodedColumns.add(key);
                BlockPos cursor = top;
                for (int depth = 0; depth < 3 && state.brokenBlocks < 860; depth++) {
                    BlockState cur = level.getBlockState(cursor);
                    if (cur.isAir()) {
                        cursor = cursor.below();
                        continue;
                    }
                    boolean fragile = isFragileBlock(level, cursor, cur);
                    if (!fragile && !(isRockOrSoil(cur) && cur.isSolidRender(level, cursor))) {
                        break;
                    }
                    boolean full = !fragile && !(cur.getBlock() instanceof SnowLayerBlock);
                    destroyBlock(level, state, cursor, cur, full,
                            dirX * (0.42D + level.random.nextDouble() * 0.45D)
                                    + (level.random.nextDouble() - 0.5D) * 0.3D,
                            0.26D + level.random.nextDouble() * 0.42D,
                            dirZ * (0.42D + level.random.nextDouble() * 0.45D)
                                    + (level.random.nextDouble() - 0.5D) * 0.3D,
                            full ? 0.88F : 0.0F, 250);
                    cursor = cursor.below();
                }
            }
        }
    }

    private static void sandstormTerrain(ServerLevel level, WaveState state, double fx, double fz, double width) {
        double radius = width * 1.05D;
        for (double ox = -radius; ox <= radius; ox += 2.0D) {
            for (double oz = -radius; oz <= radius; oz += 2.0D) {
                if (ox * ox + oz * oz > radius * radius) {
                    continue;
                }
                int bx = Mth.floor(fx + ox);
                int bz = Mth.floor(fz + oz);
                long key = packColumn(bx, bz);
                BlockPos top = surfaceBlock(level, bx, bz);
                if (top == null) {
                    continue;
                }
                BlockState topState = level.getBlockState(top);
                if (isFragileBlock(level, top, topState)) {
                    state.erodedColumns.add(key);
                    if (state.brokenBlocks < 1000) {
                        destroyBlock(level, state, top, topState, false, 0.0D, 0.0D, 0.0D, 0.0F, 0);
                    }
                } else if (isSandstormErodible(topState) && !state.erodedColumns.contains(key)
                        && state.brokenBlocks < 960 && state.fallingBlocks < 150
                        && level.random.nextFloat() < 0.35F) {
                    state.erodedColumns.add(key);
                    BlockPos cursor = top;
                    for (int depth = 0; depth < 2 && state.brokenBlocks < 960; depth++) {
                        BlockState cur = level.getBlockState(cursor);
                        if (cur.isAir()) {
                            cursor = cursor.below();
                            continue;
                        }
                        if (!isSandstormErodible(cur) || !cur.getFluidState().isEmpty()
                                || cur.hasBlockEntity()) {
                            break;
                        }
                        double rx = cursor.getX() + 0.5D - fx;
                        double rz = cursor.getZ() + 0.5D - fz;
                        double length = Math.sqrt(rx * rx + rz * rz) + 1.0E-4D;
                        double tangentX = -rz / length;
                        double tangentZ = rx / length;
                        double bias = (level.random.nextDouble() - 0.5D) * 0.35D;
                        destroyBlock(level, state, cursor, cur, true,
                                tangentX * (0.32D + level.random.nextDouble() * 0.25D) + bias,
                                0.32D + level.random.nextDouble() * 0.38D,
                                tangentZ * (0.32D + level.random.nextDouble() * 0.25D) + bias,
                                1.0F, 150);
                        cursor = cursor.below();
                    }
                }
            }
        }
    }

    private static void hitByWave(ServerPlayer player, ServerLevel level, Kind kind,
                                  LivingEntity target, Vec3 direction, double fx, double fz) {
        float damage = switch (kind) {
            case TSUNAMI -> 22.0F;
            case AVALANCHE -> 20.0F;
            case LANDSLIDE -> 24.0F;
            case SANDSTORM -> 16.0F;
            case THUNDERSTORM -> 18.0F;
        };
        target.invulnerableTime = 0;
        target.hurt(level.damageSources().playerAttack(player), damage);
        switch (kind) {
            case TSUNAMI -> {
                target.push(direction.x * 1.9D, 1.05D, direction.z * 1.9D);
                target.clearFire();
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 1), player);
                level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY() + 0.8D, target.getZ(),
                        14, 0.4D, 0.5D, 0.4D, 0.18D);
            }
            case AVALANCHE -> {
                target.push(direction.x * 1.35D, 0.85D, direction.z * 1.35D);
                target.clearFire();
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 180, 2), player);
                target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 180, 1), player);
                level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 0.9D, target.getZ(),
                        16, 0.4D, 0.5D, 0.4D, 0.12D);
                level.sendParticles(ParticleTypes.ITEM_SNOWBALL, target.getX(), target.getY() + 0.7D, target.getZ(),
                        10, 0.35D, 0.4D, 0.35D, 0.15D);
            }
            case LANDSLIDE -> {
                target.push(direction.x * 1.65D, 1.1D, direction.z * 1.65D);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 1), player);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1), player);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                        target.getX(), target.getY() + 0.8D, target.getZ(), 16, 0.4D, 0.5D, 0.4D, 0.18D);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.9D, target.getZ(),
                        12, 0.35D, 0.4D, 0.35D, 0.2D);
            }
            case SANDSTORM -> {
                target.push(direction.x * 0.85D, 0.45D, direction.z * 0.85D);
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 180, 0), player);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 1), player);
                level.sendParticles(new DustParticleOptions(new Vector3f(0.80F, 0.62F, 0.34F), 1.8F),
                        target.getX(), target.getY() + 0.9D, target.getZ(), 18, 0.45D, 0.5D, 0.45D, 0.12D);
            }
            case THUNDERSTORM -> {
                target.push(0.0D, 0.45D, 0.0D);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0), player);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 0.8D, target.getZ(),
                        16, 0.35D, 0.5D, 0.35D, 0.22D);
            }
        }
        target.hurtMarked = true;
    }

    private static void finishWave(ServerPlayer player, WaveState state) {
        ServerLevel level = player.serverLevel();
        double fx = state.end.x;
        double fz = state.end.z;
        double ground = terrainY(level, fx, fz);
        if (state.visual != null) {
            state.visual.discard();
            state.visual = null;
        }
        switch (state.kind) {
            case TSUNAMI -> level.playSound(null, fx, ground, fz,
                    SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.8F, 0.55F);
            case AVALANCHE -> {
                for (int i = 0; i < 46; i++) {
                    double angle = level.random.nextDouble() * TAU;
                    double radius = Math.sqrt(level.random.nextDouble()) * state.halfWidth * 0.9D;
                    placeSnowLayer(level, Mth.floor(fx + Math.cos(angle) * radius),
                            Mth.floor(fz + Math.sin(angle) * radius));
                }
                level.playSound(null, fx, ground, fz,
                        SoundEvents.SNOW_FALL, SoundSource.PLAYERS, 1.8F, 0.5F);
            }
            case LANDSLIDE -> {
                Vec3 center = new Vec3(fx, ground, fz);
                level.playSound(null, fx, ground, fz,
                        SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2.0F, 0.55F);
                level.playSound(null, fx, ground, fz,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.1F, 0.6F);
                level.addFreshEntity(new QuakeWave(level, center, 7.2F, 0.62F, state.direction));
                for (int i = 0; i < 6; i++) {
                    double angle = (i - 2.5D) * 0.26D;
                    Vec3 crackDir = new Vec3(
                            state.direction.x * Math.cos(angle) - state.direction.z * Math.sin(angle),
                            0.0D,
                            state.direction.x * Math.sin(angle) + state.direction.z * Math.cos(angle));
                    level.addFreshEntity(new GroundCrack(level, center.add(0.0D, 0.02D, 0.0D), crackDir, 7.5F));
                }
            }
            case SANDSTORM -> level.playSound(null, fx, ground, fz,
                    SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.3F, 0.55F);
            default -> {
            }
        }
        shake(level, new Vec3(fx, ground + 1.0D, fz), 1.4F, 12);
    }

    private static void startThunderstorm(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position();
        Set<UUID> hit = new HashSet<>();
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.6F, 1.2F);
        for (int i = 0; i < 7; i++) {
            int delay = 8 + i * 6;
            int index = i;
            BellTowerSkillScheduler.later(player, delay, p -> thunderStrike(p, center, hit, index));
        }
        for (int tick = 0; tick <= 54; tick += 3) {
            int step = tick;
            BellTowerSkillScheduler.later(player, tick, p -> stormSky(p, center, step));
        }
    }

    private static void stormSky(ServerPlayer player, Vec3 center, int tick) {
        ServerLevel level = player.serverLevel();
        double y = center.y + 11.0D;
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
                center.x, y, center.z, 4, 7.0D, 0.9D, 7.0D, 0.02D);
        level.sendParticles(ParticleTypes.RAIN,
                center.x, y - 1.0D, center.z, 10, 5.5D, 0.5D, 5.5D, 0.5D);
        if (tick % 9 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    center.x, y, center.z, 8, 5.0D, 0.8D, 5.0D, 0.15D);
        }
    }

    private static void thunderStrike(ServerPlayer player, Vec3 center, Set<UUID> hit, int index) {
        ServerLevel level = player.serverLevel();
        Vec3 target = null;
        LivingEntity nearest = nearestTarget(player, level, center, 18.0D);
        if (nearest != null && index % 3 != 2) {
            target = nearest.position();
        }
        if (target == null) {
            double angle = level.random.nextDouble() * TAU;
            double radius = 4.0D + level.random.nextDouble() * 10.0D;
            target = new Vec3(center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius);
        }
        int bx = Mth.floor(target.x);
        int bz = Mth.floor(target.z);
        double ty = terrainY(level, bx + 0.5D, bz + 0.5D);
        Vec3 strike = new Vec3(bx + 0.5D, ty, bz + 0.5D);

        LightningBolt bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
        bolt.setPos(strike.x, strike.y, strike.z);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);

        level.playSound(null, strike.x, strike.y, strike.z,
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 2.0F, 1.0F);
        level.playSound(null, strike.x, strike.y, strike.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.0F, 0.9F);
        level.sendParticles(ParticleTypes.FLASH, strike.x, strike.y + 1.0D, strike.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, strike.x, strike.y + 1.0D, strike.z,
                24, 0.8D, 1.6D, 0.8D, 0.25D);
        level.sendParticles(ParticleTypes.CLOUD, strike.x, strike.y + 0.3D, strike.z,
                10, 0.7D, 0.3D, 0.7D, 0.1D);

        AABB area = new AABB(strike, strike).inflate(4.2D);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area,
                candidate -> validTarget(player, candidate))) {
            if (!hit.add(entity.getUUID())) {
                continue;
            }
            hitByWave(player, level, Kind.THUNDERSTORM, entity, Vec3.ZERO, strike.x, strike.z);
            level.sendParticles(ParticleTypes.CRIT, entity.getX(), entity.getY() + 0.9D, entity.getZ(),
                    14, 0.35D, 0.4D, 0.35D, 0.22D);
        }
        shake(level, strike.add(0.0D, 1.0D, 0.0D), 1.6F, 10);
    }

    private static LivingEntity nearestTarget(ServerPlayer player, ServerLevel level, Vec3 center, double range) {
        LivingEntity best = null;
        double bestDistance = range * range;
        AABB area = new AABB(center, center).inflate(range);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area,
                candidate -> validTarget(player, candidate))) {
            double distance = entity.distanceToSqr(center);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    private static boolean validTarget(ServerPlayer player, LivingEntity target) {
        if (target == player || !target.isAlive() || target.isSpectator()) {
            return false;
        }
        if (target instanceof Player other && other.isCreative()) {
            return false;
        }
        if (target instanceof TamableAnimal pet && pet.isOwnedBy(player)) {
            return false;
        }
        return !player.isAlliedTo(target);
    }

    private static void shake(ServerLevel level, Vec3 center, float scale, int duration) {
        if (!Config.SCREEN_SHAKE.get()) {
            return;
        }
        float strength = (float) (Config.SHAKE_STRENGTH.get() * scale);
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 32.0D,
                new ShakePayload(center.x, center.y, center.z, strength, duration));
    }
}
