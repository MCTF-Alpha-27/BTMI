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

public class ExclamationSlash extends Entity {
    public static final int LIFE = 12;

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(ExclamationSlash.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(ExclamationSlash.class, EntityDataSerializers.FLOAT);

    public ExclamationSlash(EntityType<? extends ExclamationSlash> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public ExclamationSlash(Level level, Vec3 center, float yaw, float radius) {
        this(BTMI.EXCLAMATION_SLASH.get(), level);
        this.setPos(center.x, center.y, center.z);
        this.setYRot(yaw);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_RADIUS, radius);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 3.0F);
        builder.define(DATA_YAW, 0.0F);
    }

    public float radius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public float yaw() {
        return this.entityData.get(DATA_YAW);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > LIFE) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_RADIUS, tag.getFloat("Radius"));
        this.entityData.set(DATA_YAW, tag.getFloat("Yaw"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Radius", this.radius());
        tag.putFloat("Yaw", this.yaw());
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
