package com.btmi.entity;

import com.btmi.BTMI;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class QuakeWave extends Entity {
    public static final float INNER_RADIUS = 1.25F;
    public static final int BOUNCE_TICKS = 9;
    private static final float HALF_PI = (float) (Math.PI * 0.5D);

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(QuakeWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(QuakeWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(QuakeWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(QuakeWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(QuakeWave.class, EntityDataSerializers.INT);

    public QuakeWave(EntityType<? extends QuakeWave> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public QuakeWave(Level level, Vec3 center, float radius, float speed, Vec3 direction) {
        this(level, center, radius, speed, direction, 0);
    }

    public QuakeWave(Level level, Vec3 center, float radius, float speed, Vec3 direction, int delay) {
        this(BTMI.QUAKE_WAVE.get(), level);
        this.setPos(center.x, center.y, center.z);
        this.entityData.set(DATA_RADIUS, radius);
        this.entityData.set(DATA_SPEED, speed);
        Vec3 flat = new Vec3(direction.x, 0.0D, direction.z);
        if (flat.lengthSqr() < 1.0E-6D) {
            flat = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            flat = flat.normalize();
        }
        this.entityData.set(DATA_DIR_X, (float) flat.x);
        this.entityData.set(DATA_DIR_Z, (float) flat.z);
        this.entityData.set(DATA_DELAY, Math.max(0, delay));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 4.5F);
        builder.define(DATA_SPEED, 0.5F);
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
        builder.define(DATA_DELAY, 0);
    }

    public float radius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public float speed() {
        return this.entityData.get(DATA_SPEED);
    }

    public float dirX() {
        return this.entityData.get(DATA_DIR_X);
    }

    public float dirZ() {
        return this.entityData.get(DATA_DIR_Z);
    }

    public int delayTicks() {
        return this.entityData.get(DATA_DELAY);
    }

    public boolean isInFront(double x, double z) {
        double dx = x - this.getX();
        double dz = z - this.getZ();
        return dx * this.dirX() + dz * this.dirZ() >= 0.0D;
    }

    public float waveRadius(float age) {
        return Math.min(this.radius(), INNER_RADIUS + Math.max(0.0F, age) * Math.max(0.01F, this.speed()));
    }

    public int expansionTicks() {
        return Mth.ceil((this.radius() - INNER_RADIUS) / Math.max(0.01F, this.speed()));
    }

    public int lifeTicks() {
        return this.expansionTicks() + BOUNCE_TICKS + 2;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > this.delayTicks() + this.lifeTicks()) {
            this.discard();
            return;
        }
        if (this.level() instanceof ServerLevel level) {
            this.spawnDust(level);
        }
    }

    private void spawnDust(ServerLevel level) {
        int localAge = this.tickCount - this.delayTicks();
        if (localAge < 0 || localAge > this.expansionTicks()) {
            return;
        }
        float current = this.waveRadius(localAge);
        float baseAngle = (float) Mth.atan2(this.dirZ(), this.dirX());
        int samples = Mth.clamp((int) (current * 3.5F), 9, 22);
        for (int i = 0; i < samples; i++) {
            float angle = baseAngle + (((i + level.random.nextFloat() * 0.8F) / samples) - 0.5F) * 2.0F * HALF_PI;
            double dirX = Mth.cos(angle);
            double dirZ = Mth.sin(angle);
            double x = this.getX() + dirX * current;
            double z = this.getZ() + dirZ * current;
            BlockPos pos = findSurface(level, x, z, this.getY());
            if (pos == null) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!canRise(level, pos, state)) {
                continue;
            }
            double y = pos.getY() + 1.02D;
            double out = 0.08D + level.random.nextDouble() * 0.10D;
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, state);
            level.sendParticles(dust, x, y, z, 0,
                    dirX * out, 0.10D + level.random.nextDouble() * 0.14D, dirZ * out, 1.0D);
            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, x, y + 0.05D, z, 0,
                        dirX * out * 0.35D, 0.03D, dirZ * out * 0.35D, 1.0D);
            }
        }
    }

    public static boolean canRise(Level level, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.isSolidRender(level, pos)) {
            return false;
        }
        BlockState above = level.getBlockState(pos.above());
        if (above.isSolidRender(level, pos.above())) {
            return false;
        }
        if (state.hasBlockEntity()) {
            return false;
        }
        return state.getBlock().getExplosionResistance() <= 1000.0F;
    }

    public static BlockPos findSurface(Level level, double x, double z, double centerY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(centerY + 1.5D), Mth.floor(z));
        int minY = Mth.floor(centerY - 2.5D);
        for (int y = pos.getY(); y >= minY; y--) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (state.isSolidRender(level, pos)) {
                return canRise(level, pos, state) ? pos.immutable() : null;
            }
        }
        return null;
    }

    @Override
    public boolean save(CompoundTag tag) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_RADIUS, tag.getFloat("Radius"));
        this.entityData.set(DATA_SPEED, tag.getFloat("Speed"));
        this.entityData.set(DATA_DIR_X, tag.getFloat("DirX"));
        this.entityData.set(DATA_DIR_Z, tag.getFloat("DirZ"));
        this.entityData.set(DATA_DELAY, tag.getInt("Delay"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Radius", this.radius());
        tag.putFloat("Speed", this.speed());
        tag.putFloat("DirX", this.dirX());
        tag.putFloat("DirZ", this.dirZ());
        tag.putInt("Delay", this.delayTicks());
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
