package com.btmi.entity;

import java.util.UUID;

import com.btmi.BTMI;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class ExclamationCharge extends Entity {
    private static final EntityDataAccessor<Float> DATA_CHARGE =
            SynchedEntityData.defineId(ExclamationCharge.class, EntityDataSerializers.FLOAT);

    private UUID ownerUUID;

    public ExclamationCharge(EntityType<? extends ExclamationCharge> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public ExclamationCharge(Level level, Player owner) {
        this(BTMI.EXCLAMATION_CHARGE.get(), level);
        this.ownerUUID = owner.getUUID();
        this.updatePosition(owner);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CHARGE, 0.0F);
    }

    public float charge() {
        return this.entityData.get(DATA_CHARGE);
    }

    public void setCharge(float value) {
        this.entityData.set(DATA_CHARGE, Math.max(0.0F, Math.min(1.0F, value)));
    }

    public boolean isOwnedBy(Player player) {
        return this.ownerUUID != null && this.ownerUUID.equals(player.getUUID());
    }

    public void updatePosition(Player owner) {
        Vec3 look = owner.getLookAngle();
        Vec3 focus = owner.getEyePosition().add(look.scale(0.9D)).add(0.0D, -0.35D, 0.0D);
        this.setPos(focus.x, focus.y, focus.z);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Player owner = this.ownerUUID == null ? null : level.getPlayerByUUID(this.ownerUUID);
        if (owner == null || !owner.isAlive() || !owner.isUsingItem()
                || !owner.getUseItem().is(BTMI.EXCLAMATION_MARK.get())) {
            this.discard();
            return;
        }
        this.updatePosition(owner);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.ownerUUID = tag.getUUID("Owner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUUID != null) {
            tag.putUUID("Owner", this.ownerUUID);
        }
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
