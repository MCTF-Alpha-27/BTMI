package com.btmi.entity;

import java.util.UUID;

import com.btmi.BTMI;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class ScarletRing extends Entity {
    public static final int SPIN_TICKS = 14;
    public static final int LIFE = 30;

    private UUID ownerUUID;

    public ScarletRing(EntityType<? extends ScarletRing> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public ScarletRing(Level level, Player owner) {
        this(BTMI.SCARLET_RING.get(), level);
        this.ownerUUID = owner.getUUID();
        Vec3 pos = owner.position();
        this.setPos(pos.x, pos.y, pos.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > LIFE) {
            this.discard();
            return;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.tickCount <= SPIN_TICKS && this.ownerUUID != null) {
            Player owner = level.getPlayerByUUID(this.ownerUUID);
            if (owner != null) {
                Vec3 pos = owner.position();
                this.setPos(pos.x, pos.y, pos.z);
            }
        }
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
