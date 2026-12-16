package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.core.OrdnanceMath;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The pike-and-shot hand grenade: a black iron ball with a burning fuse. Bounces and rolls (real block collision via
 * {@link #move}), hisses and sparks, and goes off when the fuse is done. Entity damage and knockback are ours
 * ({@link OrdnanceMath#blastDamage}, vanilla cover/exposure); the vanilla explosion only supplies sound, flash and, if
 * {@code breaksBlocks} is on, TNT-rules terrain damage. Dropped into water the fuse is quenched and the ball drops as
 * an item (the pack's wet-powder rule for muskets, DECISIONS 2026-12-08).
 */
public class GrenadeEntity extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<Integer> DATA_LEFT = SynchedEntityData.defineId(GrenadeEntity.class, EntityDataSerializers.INT);
    /** No entity damage or push from the vanilla explosion: ours is applied separately, so nothing counts twice. */
    private static final ExplosionDamageCalculator SHOW_ONLY = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldDamageEntity(Explosion e, Entity entity) {
            return false;
        }

        @Override
        public float getKnockbackMultiplier(Entity entity) {
            return 0f;
        }
    };

    private int fuseTicks = 70;
    private int age;
    private int clientLeft = -1;

    public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
        super(type, level);
    }

    public GrenadeEntity(Level level, LivingEntity thrower) {
        this(Ordnance.GRENADE_ENTITY.get(), level);
        this.setOwner(thrower);
        this.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        this.fuseTicks = OrdnanceConfig.get(OrdnanceConfig.GRENADE_FUSE_TICKS);
        this.entityData.set(DATA_LEFT, this.fuseTicks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_LEFT, 70);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(Ordnance.GRENADE.get());
    }

    public int fuseLeft() {
        return OrdnanceMath.fuseLeft(this.fuseTicks, this.age);
    }

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        if (!level.isClientSide && this.isInWater()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.6f, 1.6f);
            this.spawnAtLocation(this.getItem());
            this.discard();
            return;
        }
        this.physics();
        if (level.isClientSide) {
            this.clientSparks();
            return;
        }
        if (OrdnanceMath.hissNow(this.fuseTicks, this.age, 25)) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TNT_PRIMED, SoundSource.NEUTRAL, 0.7f, 1.35f);
        }
        this.age++;
        if (this.age % 5 == 0) this.entityData.set(DATA_LEFT, this.fuseLeft());
        if (OrdnanceMath.fuseDone(this.fuseTicks, this.age)) {
            this.detonate((ServerLevel) level);
        }
    }

    private void physics() {
        this.applyGravity();
        Vec3 v = this.getDeltaMovement();
        // bounce off a body in the way (no damage: it is a thrown ball, not a shot)
        if (!this.level().isClientSide && v.lengthSqr() > 0.01) {
            Vec3 from = this.position(), to = from.add(v);
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(this.level(), this, from, to,
                    this.getBoundingBox().expandTowards(v).inflate(0.2), this::canHitEntity);
            if (hit != null) {
                v = new Vec3(-v.x * 0.25, Math.max(v.y, 0.05) * 0.5, -v.z * 0.25);
                this.setDeltaMovement(v);
                this.hasImpulse = true;
            }
        }
        this.move(MoverType.SELF, v);
        Vec3 after = this.getDeltaMovement();
        double x = after.x, y = after.y, z = after.z;
        if (this.horizontalCollision) {
            if (x == 0 && Math.abs(v.x) > 1e-4) x = -v.x * 0.4;
            if (z == 0 && Math.abs(v.z) > 1e-4) z = -v.z * 0.4;
        }
        if (this.verticalCollision) {
            y = Math.abs(v.y) > 0.12 ? -v.y * 0.35 : 0;
        }
        if (this.onGround()) { x *= 0.8; z *= 0.8; } // rolling friction
        this.setDeltaMovement(new Vec3(x, y, z).scale(0.98));
        if (this.verticalCollision && Math.abs(v.y) > 0.12 && !this.level().isClientSide) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_FALL, SoundSource.NEUTRAL,
                    (float) Math.min(0.8, Math.abs(v.y)), 0.6f);
        }
    }

    private void clientSparks() {
        int synced = this.entityData.get(DATA_LEFT);
        if (this.clientLeft < 0 || Math.abs(synced - this.clientLeft) > 6) this.clientLeft = synced;
        else this.clientLeft = Math.max(0, this.clientLeft - 1);
        int n = OrdnanceMath.sparksPerTick(this.clientLeft);
        Level level = this.level();
        double top = this.getY() + this.getBbHeight() + 0.05;
        for (int i = 0; i < n; i++) {
            level.addParticle(ParticleTypes.SMALL_FLAME, this.getX() + (this.random.nextDouble() - 0.5) * 0.1, top,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.1, (this.random.nextDouble() - 0.5) * 0.04, 0.03,
                    (this.random.nextDouble() - 0.5) * 0.04);
        }
        if (this.tickCount % 2 == 0) level.addParticle(ParticleTypes.SMOKE, this.getX(), top + 0.05, this.getZ(), 0, 0.02, 0);
    }

    private void detonate(ServerLevel level) {
        double radius = OrdnanceConfig.get(OrdnanceConfig.GRENADE_RADIUS);
        double maxDamage = OrdnanceConfig.get(OrdnanceConfig.GRENADE_DAMAGE);
        double maxPush = OrdnanceConfig.get(OrdnanceConfig.GRENADE_PUSH);
        boolean blocks = OrdnanceConfig.get(OrdnanceConfig.GRENADE_BREAKS_BLOCKS);
        Vec3 c = new Vec3(this.getX(), this.getY(0.5), this.getZ());
        Entity owner = this.getOwner();
        DamageSource src = level.damageSources().explosion(this, owner);
        this.discard();

        // our damage + push first (exposure is measured with the ball already gone)
        AABB box = new AABB(c, c).inflate(radius + 1);
        for (Entity e : level.getEntities(this, box, e -> e.isAlive() && !e.isSpectator())) {
            Vec3 at = new Vec3(e.getX(), e.getY(0.5), e.getZ());
            double d = at.distanceTo(c);
            if (d >= radius) continue;
            double exposure = Explosion.getSeenPercent(c, e);
            double dmg = OrdnanceMath.blastDamage(d, radius, maxDamage, exposure);
            if (dmg > 0.01 && e instanceof LivingEntity) e.hurt(src, (float) dmg); // items, arrows etc. are only pushed
            double resist = e instanceof LivingEntity le ? le.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE) : 0;
            double push = OrdnanceMath.blastPush(d, radius, maxPush, exposure, resist);
            if (push > 0.01) {
                Vec3 dir = at.subtract(c);
                dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : dir.normalize();
                e.push(dir.x * push, dir.y * push * 0.6 + push * 0.25, dir.z * push);
                e.hurtMarked = true; // players get the velocity packet
            }
        }
        // sound, flash, and (flag) a small TNT-rules blast
        level.explode(this, src, SHOW_ONLY, c.x, c.y, c.z, blocks ? 2.0f : 1.5f, false,
                blocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.6, 0.4, 0.6, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 24, 0.9, 0.5, 0.9, 0.04);
        level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 6, 0.3, 0.2, 0.3, 0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuse", this.fuseTicks);
        tag.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Fuse")) this.fuseTicks = tag.getInt("Fuse");
        else this.fuseTicks = OrdnanceConfig.get(OrdnanceConfig.GRENADE_FUSE_TICKS);
        this.age = tag.getInt("Age");
        this.entityData.set(DATA_LEFT, this.fuseLeft());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 64 * 64;
    }
}
