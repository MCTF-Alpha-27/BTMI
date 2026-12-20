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

public class FlameWingBurst extends Entity {
    public static final int LIFE = 12;

    private static final EntityDataAccessor<Float> DATA_SIZE =
            SynchedEntityData.defineId(FlameWingBurst.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(FlameWingBurst.class, EntityDataSerializers.INT);

    public FlameWingBurst(EntityType<? extends FlameWingBurst> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public FlameWingBurst(Level level, Vec3 position, float size, int delay) {
        this(BTMI.FLAME_WING_BURST.get(), level);
        this.setPos(position.x, position.y, position.z);
        this.entityData.set(DATA_SIZE, size);
        this.entityData.set(DATA_DELAY, Math.max(0, delay));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SIZE, 1.0F);
        builder.define(DATA_DELAY, 0);
    }

    public float size() {
        return this.entityData.get(DATA_SIZE);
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
        this.entityData.set(DATA_SIZE, tag.getFloat("Size"));
        this.entityData.set(DATA_DELAY, tag.getInt("Delay"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Size", this.size());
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
