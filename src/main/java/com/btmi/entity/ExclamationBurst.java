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

public class ExclamationBurst extends Entity {
    public static final int LIFE = 14;

    private static final EntityDataAccessor<Float> DATA_SIZE =
            SynchedEntityData.defineId(ExclamationBurst.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GROUND =
            SynchedEntityData.defineId(ExclamationBurst.class, EntityDataSerializers.BOOLEAN);

    public ExclamationBurst(EntityType<? extends ExclamationBurst> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public ExclamationBurst(Level level, Vec3 position, float size, boolean ground) {
        this(BTMI.EXCLAMATION_BURST.get(), level);
        this.setPos(position.x, position.y, position.z);
        this.entityData.set(DATA_SIZE, size);
        this.entityData.set(DATA_GROUND, ground);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SIZE, 1.0F);
        builder.define(DATA_GROUND, false);
    }

    public float size() {
        return this.entityData.get(DATA_SIZE);
    }

    public boolean ground() {
        return this.entityData.get(DATA_GROUND);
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
        this.entityData.set(DATA_SIZE, tag.getFloat("Size"));
        this.entityData.set(DATA_GROUND, tag.getBoolean("Ground"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Size", this.size());
        tag.putBoolean("Ground", this.ground());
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
