package com.btmi.entity;

import org.joml.Vector3f;

import com.btmi.BTMI;
import com.btmi.Config;
import com.btmi.network.ShakePayload;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class LightOrb extends ThrowableItemProjectile {
    private static final int MAX_LIFE_TICKS = 100;
    private static final double TAU = Math.PI * 2.0D;

    private boolean projectionShot;

    public LightOrb(EntityType<? extends LightOrb> entityType, Level level) {
        super(entityType, level);
    }

    public LightOrb(Level level, LivingEntity shooter) {
        super(BTMI.LIGHT_ORB_ENTITY.get(), shooter, level);
    }

    public void setProjectionShot(boolean projectionShot) {
        this.projectionShot = projectionShot;
    }

    public boolean isProjectionShot() {
        return this.projectionShot;
    }

    @Override
    protected Item getDefaultItem() {
        return BTMI.LIGHT_ORB.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0D;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.86F, 0.52F), 1.0F),
                    this.getX(), this.getY(), this.getZ(), 1, 0.05D, 0.05D, 0.05D, 0.01D);
            if (this.tickCount % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        this.getX(), this.getY(), this.getZ(), 1, 0.04D, 0.04D, 0.04D, 0.01D);
            }
        }
        if (this.tickCount > MAX_LIFE_TICKS) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        target.hurt(this.damageSources().thrown(this, owner), Config.DASH_ORB_DAMAGE.get().floatValue());
        if (owner instanceof LivingEntity livingOwner) {
            livingOwner.setLastHurtMob(target);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        this.radiantBurst(serverLevel);
        serverLevel.addFreshEntity(new ProjectionShockwave(serverLevel, this.position(), 2.4F, false));
        serverLevel.addFreshEntity(new ProjectionShockwave(serverLevel,
                this.position().add(0.0D, -0.2D, 0.0D), 3.4F, true));
        serverLevel.addFreshEntity(new ProjectionShockwave(serverLevel,
                this.position().add(0.0D, 0.1D, 0.0D), 1.6F, false));
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.3F, 1.25F);
        this.discard();
    }

    private void radiantBurst(ServerLevel level) {
        Vec3 impact = this.position();
        Vec3 center = impact.add(0.0D, 0.2D, 0.0D);
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.42F), 1.5F);
        DustParticleOptions cyan = new DustParticleOptions(new Vector3f(0.68F, 0.88F, 1.0F), 1.4F);

        int rays = this.projectionShot ? 14 : 28;
        for (int i = 0; i < rays; i++) {
            double angle = i * TAU / rays + level.random.nextDouble() * 0.12D;
            double speed = 0.45D + level.random.nextDouble() * 0.55D;
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.10D + level.random.nextDouble() * 0.28D;
            DustParticleOptions color = i % 2 == 0 ? gold : cyan;
            level.sendParticles(color, center.x, center.y, center.z, 0, vx, vy, vz, 1.0D);
            if (i % 3 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z,
                        0, vx * 0.8D, vy * 0.7D, vz * 0.8D, 1.0D);
            }
        }

        int steps = this.projectionShot ? 16 : 28;
        for (int i = 0; i < steps; i++) {
            double y = i * 0.35D;
            double angle = i * 0.55D;
            double radius = 0.55D * (1.0D - y / (steps * 0.35D + 0.1D)) + 0.08D;
            for (int side = 0; side < 2; side++) {
                double a = angle + side * Math.PI;
                double x = impact.x + Math.cos(a) * radius;
                double z = impact.z + Math.sin(a) * radius;
                level.sendParticles(ParticleTypes.END_ROD, x, impact.y + y, z,
                        1, 0.02D, 0.04D, 0.02D, 0.01D);
                if (i % 2 == 0) {
                    level.sendParticles(side == 0 ? gold : cyan, x, impact.y + y, z,
                            1, 0.04D, 0.05D, 0.04D, 0.02D);
                }
            }
        }

        int petals = this.projectionShot ? 16 : 30;
        for (int i = 0; i < petals; i++) {
            double angle = i * TAU / petals + level.random.nextDouble() * 0.15D;
            double radius = 1.2D + level.random.nextDouble() * 1.8D;
            double x = impact.x + Math.cos(angle) * radius;
            double z = impact.z + Math.sin(angle) * radius;
            level.sendParticles(ParticleTypes.ENCHANT, x, impact.y + level.random.nextDouble() * 0.6D, z,
                    1, 0.08D, 0.12D, 0.08D, 0.04D);
            if (i % 2 == 0) {
                level.sendParticles(i % 4 == 0 ? gold : cyan, x, impact.y + 0.15D, z,
                        1, 0.10D, 0.10D, 0.10D, 0.03D);
            }
        }

        level.sendParticles(ParticleTypes.FLASH, impact.x, impact.y + 0.2D, impact.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.FIREWORK, center.x, center.y, center.z,
                this.projectionShot ? 12 : 28, 0.55D, 0.45D, 0.55D, 0.12D);
        level.sendParticles(ParticleTypes.CRIT, center.x, center.y, center.z,
                this.projectionShot ? 12 : 24, 0.7D, 0.6D, 0.7D, 0.18D);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z,
                this.projectionShot ? 8 : 18, 0.5D, 0.8D, 0.5D, 0.12D);

        if (Config.SCREEN_SHAKE.get()) {
            float strength = (float) (Config.SHAKE_STRENGTH.get() * (this.projectionShot ? 0.45D : 0.85D));
            PacketDistributor.sendToPlayersNear(level, null, impact.x, impact.y, impact.z, 32.0D,
                    new ShakePayload(impact.x, impact.y, impact.z, strength, 8));
        }
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.3F, 1.25F);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.5F, 1.1F);
    }
}
