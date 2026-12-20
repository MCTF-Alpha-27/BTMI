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

public class ScarletPulse extends Entity {
    public static final int LIFE = 14;

    private static final EntityDataAccessor<Float> DATA_START_RADIUS =
            SynchedEntityData.defineId(ScarletPulse.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_END_RADIUS =
            SynchedEntityData.defineId(ScarletPulse.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(ScarletPulse.class, EntityDataSerializers.INT);

    public ScarletPulse(EntityType<? extends ScarletPulse> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public ScarletPulse(Level level, Vec3 position, float startRadius, float endRadius, int delay) {
        this(BTMI.SCARLET_PULSE.get(), level);
        this.setPos(position.x, position.y, position.z);
        this.entityData.set(DATA_START_RADIUS, startRadius);
        this.entityData.set(DATA_END_RADIUS, endRadius);
        this.entityData.set(DATA_DELAY, Math.max(0, delay));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_START_RADIUS, 1.0F);
        builder.define(DATA_END_RADIUS, 4.5F);
        builder.define(DATA_DELAY, 0);
    }

    public float startRadius() {
        return this.entityData.get(DATA_START_RADIUS);
    }

    public float endRadius() {
        return this.entityData.get(DATA_END_RADIUS);
    }

    public int delayTicks() {
        return this.entityData.get(DATA_DELAY);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > this.delayTicks() + LIFE) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_START_RADIUS, tag.getFloat("StartRadius"));
        this.entityData.set(DATA_END_RADIUS, tag.getFloat("EndRadius"));
        this.entityData.set(DATA_DELAY, tag.getInt("Delay"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("StartRadius", this.startRadius());
        tag.putFloat("EndRadius", this.endRadius());
        tag.putInt("Delay", this.delayTicks());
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
