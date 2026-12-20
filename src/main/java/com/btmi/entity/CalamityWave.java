package com.btmi.entity;

import com.btmi.BTMI;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class CalamityWave extends Entity {
    public static final int TSUNAMI = 0;
    public static final int AVALANCHE = 1;
    public static final int LANDSLIDE = 2;
    public static final int SANDSTORM = 3;

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_WIDTH =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEIGHT =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PROGRESS =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(CalamityWave.class, EntityDataSerializers.FLOAT);

    public CalamityWave(EntityType<? extends CalamityWave> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public CalamityWave(Level level, int kind, Vec3 position, Vec3 direction,
                        float halfWidth, float height) {
        this(BTMI.CALAMITY_WAVE.get(), level);
        this.setPos(position.x, position.y, position.z);
        Vec3 flat = new Vec3(direction.x, 0.0D, direction.z);
        if (flat.lengthSqr() < 1.0E-6D) {
            flat = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            flat = flat.normalize();
        }
        this.entityData.set(DATA_KIND, kind);
        this.entityData.set(DATA_WIDTH, halfWidth);
        this.entityData.set(DATA_HEIGHT, height);
        this.entityData.set(DATA_PROGRESS, 0.0F);
        this.entityData.set(DATA_DIR_X, (float) flat.x);
        this.entityData.set(DATA_DIR_Z, (float) flat.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_WIDTH, 5.0F);
        builder.define(DATA_HEIGHT, 3.0F);
        builder.define(DATA_PROGRESS, 0.0F);
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
    }

    public void updateWave(double x, double y, double z, float halfWidth, float height, float progress) {
        this.setPos(x, y, z);
        this.entityData.set(DATA_WIDTH, halfWidth);
        this.entityData.set(DATA_HEIGHT, height);
        this.entityData.set(DATA_PROGRESS, progress);
    }

    public int kind() {
        return this.entityData.get(DATA_KIND);
    }

    public float halfWidth() {
        return this.entityData.get(DATA_WIDTH);
    }

    public float height() {
        return this.entityData.get(DATA_HEIGHT);
    }

    public float progress() {
        return this.entityData.get(DATA_PROGRESS);
    }

    public float dirX() {
        return this.entityData.get(DATA_DIR_X);
    }

    public float dirZ() {
        return this.entityData.get(DATA_DIR_Z);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount > 400) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_KIND, tag.getInt("Kind"));
        this.entityData.set(DATA_WIDTH, tag.getFloat("Width"));
        this.entityData.set(DATA_HEIGHT, tag.getFloat("Height"));
        this.entityData.set(DATA_PROGRESS, tag.getFloat("Progress"));
        this.entityData.set(DATA_DIR_X, tag.getFloat("DirX"));
        this.entityData.set(DATA_DIR_Z, tag.getFloat("DirZ"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Kind", this.kind());
        tag.putFloat("Width", this.halfWidth());
        tag.putFloat("Height", this.height());
        tag.putFloat("Progress", this.progress());
        tag.putFloat("DirX", this.dirX());
        tag.putFloat("DirZ", this.dirZ());
    }

    @Override
    public boolean save(CompoundTag tag) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0D * 128.0D;
    }
}
