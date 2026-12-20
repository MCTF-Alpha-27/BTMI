package com.btmi.entity;

import com.btmi.BTMI;
import com.btmi.item.DeathSignHandler;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class DeathSignSentinel extends Entity implements ItemSupplier {
    private static final int MODE_IDLE = 0;
    private static final int MODE_RAM = 1;
    private static final int MODE_DETONATE = 2;
    private static final int MODE_HUNT_APPROACH = 3;
    private static final int MODE_HUNT_ORBIT = 4;
    private static final int MODE_HUNT_PIERCE = 5;
    private static final int MODE_HUNT_RETURN = 6;

    private static final double RAM_SPEED = 1.4D;
    private static final double DETONATE_SPEED = 2.2D;
    private static final double HUNT_APPROACH_SPEED = 1.25D;
    private static final double HUNT_PIERCE_SPEED = 1.7D;
    private static final double HUNT_RETURN_SPEED = 1.3D;
    private static final int RAM_DURATION = 10;
    private static final int DETONATE_DURATION = 120;
    private static final double FORMATION_RADIUS = 16.0D;
    private static final double LATERAL_BIAS = 0.40D;
    private static final double[][] PAIR_SLOTS = {
            {1.60D, 0.50D, 1.15D},
            {2.50D, 0.35D, 1.28D},
            {2.05D, 0.20D, 1.45D},
            {2.95D, 0.10D, 1.60D}
    };
    private static final double[] CENTER_SLOT = {0.0D, 0.25D, 2.55D};

    private static final EntityDataAccessor<Float> TIP_PITCH =
            SynchedEntityData.defineId(DeathSignSentinel.class, EntityDataSerializers.FLOAT);

    private UUID ownerUUID;
    private int ownerHand;
    private int ownerSlot;
    private float prevTipPitch;
    private int mode = MODE_IDLE;
    private int timer;
    private Vec3 dashDir = Vec3.ZERO;
    private UUID huntTargetUUID;
    private double huntAngle;
    private double huntHeightOffset;
    private int huntTimer;
    private boolean huntHitDone;
    private double huntTraveled;
    private double huntTravelLimit;
    private Vec3 huntPierceDir = Vec3.ZERO;
    private final Set<UUID> ramHit = new HashSet<>();

    public DeathSignSentinel(EntityType<? extends DeathSignSentinel> entityType, Level level) {
        super(entityType, level);
    }

    public DeathSignSentinel(Level level, Player owner, int hand) {
        super(BTMI.DEATH_SIGN_SENTINEL.get(), level);
        this.ownerUUID = owner.getUUID();
        this.ownerHand = hand;
        this.ownerSlot = hand == InteractionHand.OFF_HAND.ordinal()
                ? Inventory.SLOT_OFFHAND
                : owner.getInventory().selected;
        this.setPos(owner.getX(), owner.getY() + 1.2D, owner.getZ());
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TIP_PITCH, 0.0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        if (compound.hasUUID("Owner")) {
            this.ownerUUID = compound.getUUID("Owner");
        }
        this.ownerHand = compound.getInt("Hand");
        this.ownerSlot = compound.getInt("Slot");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        if (this.ownerUUID != null) {
            compound.putUUID("Owner", this.ownerUUID);
        }
        compound.putInt("Hand", this.ownerHand);
        compound.putInt("Slot", this.ownerSlot);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(BTMI.DEATH_SIGN.get());
    }

    public int getOwnerHand() {
        return this.ownerHand;
    }

    public int getOwnerSlot() {
        return this.ownerSlot;
    }

    public float getTipPitch() {
        return this.entityData.get(TIP_PITCH);
    }

    public float getTipPitch(float partialTick) {
        return Mth.lerp(partialTick, this.prevTipPitch, this.getTipPitch());
    }

    public boolean isOwnedBy(Player player) {
        return this.ownerUUID != null && this.ownerUUID.equals(player.getUUID());
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------
    // 行为
    // ------------------------------------------------------------------

    private void faceDirection(Vec3 direction) {
        Vec3 dir = normalizeOr(direction, Vec3.ZERO);
        if (dir.lengthSqr() < 1.0E-6D) {
            return;
        }
        // Minecraft 中 yaw 对应的前方 = (sin yaw, 0, -cos yaw)，反解即 yaw = atan2(dir.x, -dir.z)
        this.setYRot((float) (Mth.atan2(dir.x, -dir.z) * (180.0D / Math.PI)));
        this.entityData.set(TIP_PITCH, (float) Math.asin(Math.max(-1.0D, Math.min(1.0D, dir.y))));
    }

    public void startRam(Vec3 direction) {
        this.mode = MODE_RAM;
        this.timer = RAM_DURATION;
        this.dashDir = normalizeOr(direction, Vec3.ZERO);
        this.faceDirection(this.dashDir);
        this.ramHit.clear();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.4F);
        }
    }

    public void startDetonate(Vec3 direction) {
        this.mode = MODE_DETONATE;
        this.timer = DETONATE_DURATION;
        this.dashDir = normalizeOr(direction, Vec3.ZERO);
        this.faceDirection(this.dashDir);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.5F, 1.6F);
        }
    }

    public void startHunt(LivingEntity target, int index, int count, double angleOffset) {
        this.mode = MODE_HUNT_APPROACH;
        this.huntTargetUUID = target.getUUID();
        this.huntAngle = angleOffset + Math.PI * 2.0D * index / Math.max(1, count);
        this.huntHeightOffset = index % 2 == 0 ? 0.35D : -0.10D;
        this.huntTimer = 0;
        this.huntHitDone = false;
        this.huntTraveled = 0.0D;
        this.huntTravelLimit = 0.0D;
        this.huntPierceDir = Vec3.ZERO;
        this.ramHit.clear();
        this.noPhysics = true;
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void tick() {
        this.prevTipPitch = this.getTipPitch();
        super.tick();

        if (this.level().isClientSide) {
            // 客户端只负责一点点环绕光点
            if (this.tickCount % 3 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getRandomX(0.5D), this.getY() + 0.35D, this.getRandomZ(0.5D), 0.0D, 0.0D, 0.0D);
            }
            return;
        }

        ServerLevel level = (ServerLevel) this.level();
        Player owner = this.resolveOwner(level);
        switch (this.mode) {
            case MODE_RAM -> this.tickRam(level, owner);
            case MODE_DETONATE -> this.tickDetonate(level, owner);
            case MODE_HUNT_APPROACH -> this.tickHuntApproach(level, owner);
            case MODE_HUNT_ORBIT -> this.tickHuntOrbit(level, owner);
            case MODE_HUNT_PIERCE -> this.tickHuntPierce(level, owner);
            case MODE_HUNT_RETURN -> this.tickHuntReturn(level, owner);
            default -> this.tickHover(level, owner);
        }
    }

    private Player resolveOwner(ServerLevel level) {
        if (this.ownerUUID == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(this.ownerUUID);
    }

    private void tickHover(ServerLevel level, Player owner) {
        this.noPhysics = true;
        if (owner == null) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (!owner.isAlive()) {
            this.discard();
            return;
        }
        if (!owner.getInventory().getItem(this.ownerSlot).is(BTMI.DEATH_SIGN_RECALL.get())) {
            this.discard();
            return;
        }

        Vec3 target = this.hoverTarget(level, owner);
        this.faceDirection(owner.getLookAngle());
        Vec3 delta = target.subtract(this.position()).scale(0.35D);
        this.move(MoverType.SELF, delta);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private Vec3 hoverTarget(ServerLevel level, Player owner) {
        Vec3 look = owner.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        if (forward.lengthSqr() < 1.0E-6D) {
            float yawRad = owner.getYRot() * ((float) Math.PI / 180.0F);
            forward = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        } else {
            forward = forward.normalize();
        }
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        List<DeathSignSentinel> members = formationMembers(level, owner);
        int count = Math.max(1, members.size());
        int rank = members.indexOf(this);
        if (rank < 0) {
            rank = 0;
        }
        double lateral;
        double forwardOffset;
        double height;
        boolean centerSlot = count % 2 == 1 && rank == count - 1;
        if (centerSlot) {
            lateral = CENTER_SLOT[0] + LATERAL_BIAS;
            forwardOffset = CENTER_SLOT[1];
            height = CENTER_SLOT[2];
        } else {
            int pair = Math.min(rank / 2, PAIR_SLOTS.length - 1);
            double[] slot = PAIR_SLOTS[pair];
            lateral = (rank % 2 == 0 ? slot[0] : -slot[0]) + LATERAL_BIAS;
            forwardOffset = slot[1];
            height = slot[2];
        }
        double bob = Math.sin(level.getGameTime() * 0.18D) * 0.15D;
        return owner.position()
                .add(right.scale(lateral))
                .add(forward.scale(forwardOffset))
                .add(0.0D, height + bob, 0.0D);
    }

    private LivingEntity huntTarget(ServerLevel level) {
        if (this.huntTargetUUID == null) {
            return null;
        }
        Entity entity = level.getEntities().get(this.huntTargetUUID);
        return entity instanceof LivingEntity living ? living : null;
    }

    private static Vec3 targetCenter(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
    }

    private Vec3 huntOrbitPoint(LivingEntity target) {
        Vec3 center = targetCenter(target);
        double radius = 2.2D + target.getBbWidth() * 0.5D;
        return new Vec3(
                center.x + Math.cos(this.huntAngle) * radius,
                center.y + this.huntHeightOffset,
                center.z + Math.sin(this.huntAngle) * radius);
    }

    private void tickHuntApproach(ServerLevel level, Player owner) {
        this.noPhysics = true;
        if (owner == null) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        LivingEntity target = this.huntTarget(level);
        if (target == null || !target.isAlive()) {
            this.beginHuntReturn();
            return;
        }
        Vec3 approach = this.huntOrbitPoint(target);
        Vec3 delta = approach.subtract(this.position());
        double dist = delta.length();
        if (dist <= HUNT_APPROACH_SPEED || ++this.huntTimer > 120) {
            this.mode = MODE_HUNT_ORBIT;
            this.huntTimer = 0;
            this.faceDirection(targetCenter(target).subtract(this.position()));
            return;
        }
        Vec3 motion = delta.scale(HUNT_APPROACH_SPEED / dist);
        this.move(MoverType.SELF, motion);
        this.setDeltaMovement(Vec3.ZERO);
        this.faceDirection(motion);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(),
                1, 0.05D, 0.05D, 0.05D, 0.02D);
        if (this.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(),
                    2, 0.12D, 0.12D, 0.12D, 0.04D);
        }
    }

    private void tickHuntOrbit(ServerLevel level, Player owner) {
        this.noPhysics = true;
        if (owner == null) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        LivingEntity target = this.huntTarget(level);
        if (target == null || !target.isAlive()) {
            this.beginHuntReturn();
            return;
        }
        Vec3 orbit = this.huntOrbitPoint(target);
        Vec3 delta = orbit.subtract(this.position());
        double dist = delta.length();
        if (dist > 0.03D) {
            double step = Math.min(dist, 1.1D);
            this.move(MoverType.SELF, delta.scale(step / dist));
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.faceDirection(targetCenter(target).subtract(this.position()));
        if (this.tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(),
                    1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    public boolean beginHuntPierce(LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        Vec3 delta = targetCenter(target).subtract(this.position());
        if (delta.lengthSqr() < 1.0E-6D) {
            this.huntPierceDir = new Vec3(Math.cos(this.huntAngle), 0.0D, Math.sin(this.huntAngle));
            this.huntTravelLimit = 3.0D;
        } else {
            this.huntPierceDir = delta.normalize();
            this.huntTravelLimit = delta.length() + 3.2D;
        }
        this.mode = MODE_HUNT_PIERCE;
        this.huntTimer = 0;
        this.huntHitDone = false;
        this.huntTraveled = 0.0D;
        this.faceDirection(this.huntPierceDir);
        return true;
    }

    public boolean isHuntingOrbit() {
        return this.mode == MODE_HUNT_ORBIT;
    }

    public boolean isHuntMode() {
        return this.mode >= MODE_HUNT_APPROACH && this.mode <= MODE_HUNT_RETURN;
    }

    public void abandonHunt() {
        if (this.mode >= MODE_HUNT_APPROACH && this.mode <= MODE_HUNT_PIERCE) {
            this.beginHuntReturn();
        }
    }

    private void tickHuntPierce(ServerLevel level, Player owner) {
        this.noPhysics = true;
        if (owner == null) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        this.huntTimer++;
        LivingEntity target = this.huntTarget(level);
        if (!this.huntHitDone && target != null && target.isAlive()) {
            Vec3 aim = targetCenter(target).subtract(this.position());
            if (aim.lengthSqr() > 1.0E-6D) {
                this.huntPierceDir = this.huntPierceDir.scale(0.55D)
                        .add(aim.normalize().scale(0.45D)).normalize();
            }
        }
        Vec3 previous = this.position();
        this.move(MoverType.SELF, this.huntPierceDir.scale(HUNT_PIERCE_SPEED));
        this.setDeltaMovement(Vec3.ZERO);
        this.faceDirection(this.huntPierceDir);
        this.huntTraveled += HUNT_PIERCE_SPEED;
        if (!this.huntHitDone && target != null && target.isAlive()) {
            AABB box = target.getBoundingBox().inflate(0.65D);
            if (box.contains(this.position()) || box.clip(previous, this.position()).isPresent()) {
                this.huntHitDone = true;
                if (owner instanceof ServerPlayer serverPlayer) {
                    DeathSignHandler.onSentinelPierce(serverPlayer, this, target);
                }
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(),
                1, 0.04D, 0.04D, 0.04D, 0.01D);
        if ((this.huntHitDone && this.huntTraveled >= this.huntTravelLimit)
                || this.huntTimer > 100 || target == null || !target.isAlive()) {
            this.beginHuntReturn();
        }
    }

    private void beginHuntReturn() {
        this.mode = MODE_HUNT_RETURN;
        this.huntTimer = 0;
        this.noPhysics = true;
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void tickHuntReturn(ServerLevel level, Player owner) {
        this.noPhysics = true;
        if (owner == null) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (!owner.isAlive() || !owner.getInventory().getItem(this.ownerSlot).is(BTMI.DEATH_SIGN_RECALL.get())) {
            this.discard();
            return;
        }
        Vec3 target = this.hoverTarget(level, owner);
        Vec3 delta = target.subtract(this.position());
        double dist = delta.length();
        if (dist <= HUNT_RETURN_SPEED * 1.5D || ++this.huntTimer > 160) {
            this.mode = MODE_IDLE;
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 motion = delta.scale(HUNT_RETURN_SPEED / dist);
        this.move(MoverType.SELF, motion);
        this.setDeltaMovement(Vec3.ZERO);
        this.faceDirection(motion);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(),
                1, 0.04D, 0.04D, 0.04D, 0.01D);
    }

    private void tickRam(ServerLevel level, Player owner) {
        this.noPhysics = false;
        this.move(MoverType.SELF, this.dashDir.scale(RAM_SPEED));

        AABB area = this.getBoundingBox().inflate(1.2D);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (target == owner || (this.ownerUUID != null && this.ownerUUID.equals(target.getUUID()))) {
                continue;
            }
            if (this.ramHit.add(target.getUUID())) {
                target.invulnerableTime = 0;
                target.hurt(level.damageSources().indirectMagic(this, owner),
                        com.btmi.Config.DEATH_SIGN_RAM_DAMAGE.get().floatValue());
                Vec3 push = this.dashDir.normalize().scale(1.2D);
                target.push(push.x, 0.4D, push.z);
                target.hurtMarked = true;
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D, target.getZ(),
                        10, 0.3D, 0.3D, 0.3D, 0.15D);
            }
        }

        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(),
                6, 0.2D, 0.2D, 0.2D, 0.05D);

        if (--this.timer <= 0 || this.horizontalCollision || this.verticalCollision) {
            this.mode = MODE_IDLE;
            this.ramHit.clear();
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void tickDetonate(ServerLevel level, Player owner) {
        this.noPhysics = false;
        this.move(MoverType.SELF, this.dashDir.scale(DETONATE_SPEED));

        boolean hitBlock = this.horizontalCollision || this.verticalCollision || this.onGround();
        LivingEntity hitEntity = null;
        AABB area = this.getBoundingBox().inflate(0.8D);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (target == owner || (this.ownerUUID != null && this.ownerUUID.equals(target.getUUID()))) {
                continue;
            }
            hitEntity = target;
            break;
        }

        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(),
                12, 0.25D, 0.25D, 0.25D, 0.1D);

        if (hitBlock || hitEntity != null || --this.timer <= 0) {
            this.detonate(level, owner, hitEntity);
        }
    }

    private void detonate(ServerLevel level, Player owner, LivingEntity directHit) {
        float radius = com.btmi.Config.DEATH_SIGN_EXPLOSION_RADIUS.get().floatValue();
        Level.ExplosionInteraction interaction = com.btmi.Config.DEATH_SIGN_EXPLOSION_BREAKS_BLOCKS.get()
                ? Level.ExplosionInteraction.BLOCK
                : Level.ExplosionInteraction.NONE;

        level.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 3, 1.0D, 1.0D, 1.0D, 0.0D);
        level.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.8F);
        level.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.0F, 1.2F);

        level.explode(this, this.getX(), this.getY(), this.getZ(), radius, interaction);

        if (directHit != null) {
            directHit.invulnerableTime = 0;
            directHit.hurt(level.damageSources().indirectMagic(this, owner), radius * 2.0F);
        }

        this.discard();
    }

    private static List<DeathSignSentinel> formationMembers(ServerLevel level, Player owner) {
        List<DeathSignSentinel> members = new ArrayList<>();
        for (DeathSignSentinel sentinel : level.getEntitiesOfClass(DeathSignSentinel.class,
                owner.getBoundingBox().inflate(FORMATION_RADIUS),
                candidate -> candidate.isOwnedBy(owner) && !candidate.isRemoved())) {
            members.add(sentinel);
        }
        members.sort(Comparator.comparingInt(Entity::getId));
        return members;
    }

    private static Vec3 normalizeOr(Vec3 value, Vec3 fallback) {
        if (value == null || value.lengthSqr() < 1.0E-6D) {
            return fallback;
        }
        return value.normalize();
    }
}
