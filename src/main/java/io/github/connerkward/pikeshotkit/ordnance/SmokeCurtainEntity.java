package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.core.OrdnanceMath;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The standing smoke of a smoke pot: an invisible, server-owned entity that lives {@code smoke_pot.seconds}. Clients draw
 * the smoke from it (campfire smoke, always-visible particles) inside a box 10 long x 4 high x 2.5 thick that grows over
 * the first 2 s and thins over the last 5 s. On the server it is the sight blocker {@link SmokeSight} tests lines against.
 */
public class SmokeCurtainEntity extends Entity {
    public static final double HALF_W = 5.0, HALF_H = 2.0, HALF_D = 1.25;
    public static final int GROW_TICKS = 40, FADE_TICKS = 100;
    private static final EntityDataAccessor<Integer> DATA_AGE = SynchedEntityData.defineId(SmokeCurtainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(SmokeCurtainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(SmokeCurtainEntity.class, EntityDataSerializers.FLOAT);

    /** Live curtains on the server (weak: a curtain that is gone can never block sight). */
    static final Set<SmokeCurtainEntity> LIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private int age;

    public SmokeCurtainEntity(EntityType<? extends SmokeCurtainEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static SmokeCurtainEntity spawn(ServerLevel level, Vec3 at, float yawRad, Entity owner) {
        SmokeCurtainEntity c = new SmokeCurtainEntity(Ordnance.SMOKE_CURTAIN.get(), level);
        c.setPos(at.x, at.y, at.z);
        c.entityData.set(DATA_YAW, yawRad);
        c.entityData.set(DATA_LIFE, OrdnanceConfig.get(OrdnanceConfig.SMOKE_SECONDS) * 20);
        level.addFreshEntity(c);
        return c;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_AGE, 0);
        b.define(DATA_LIFE, 600);
        b.define(DATA_YAW, 0f);
    }

    public int age() {
        return this.age;
    }

    public int life() {
        return this.entityData.get(DATA_LIFE);
    }

    public float yawRad() {
        return this.entityData.get(DATA_YAW);
    }

    public double scale() {
        return OrdnanceMath.curtainScale(this.age, GROW_TICKS);
    }

    /** Centre of the box (the entity stands on the ground at the box's bottom). */
    public Vec3 centre() {
        return new Vec3(this.getX(), this.getY() + HALF_H * this.scale() - 0.2, this.getZ());
    }

    public boolean blocks(Vec3 a, Vec3 b) {
        double s = this.scale();
        Vec3 c = this.centre();
        return OrdnanceMath.segmentHitsCurtain(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z, this.yawRad(),
                HALF_W * s, HALF_H * s, HALF_D * Math.max(s, 0.6));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            int synced = this.entityData.get(DATA_AGE);
            this.age = Math.abs(synced - this.age) > 30 ? synced : this.age + 1;
            this.emit();
            return;
        }
        this.age++;
        if (this.age % 20 == 0) this.entityData.set(DATA_AGE, this.age);
        if (this.age >= this.life()) this.discard();
    }

    private void emit() {
        double density = OrdnanceMath.curtainDensity(this.age, this.life(), FADE_TICKS);
        double s = this.scale();
        int n = (int) Math.round(9 * density * (0.5 + 0.5 * s));
        if (this.age < 6) n += 20; // the burst
        Vec3 c = this.centre();
        double cos = Math.cos(this.yawRad()), sin = Math.sin(this.yawRad());
        Level level = this.level();
        for (int i = 0; i < n; i++) {
            double lx = (this.random.nextDouble() * 2 - 1) * HALF_W * s;
            double lz = (this.random.nextDouble() * 2 - 1) * HALF_D * Math.max(s, 0.6);
            double ly = (this.random.nextDouble() * 2 - 1) * HALF_H * s * 0.8;
            double x = c.x + lx * cos - lz * sin, z = c.z + lx * sin + lz * cos;
            ParticleOptions p = this.random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE;
            double up = p == ParticleTypes.LARGE_SMOKE ? 0.01 : 0.004;
            level.addAlwaysVisibleParticle(p, true, x, c.y + ly - 0.6, z,
                    (this.random.nextDouble() - 0.5) * 0.02, up, (this.random.nextDouble() - 0.5) * 0.02);
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!this.level().isClientSide) LIVE.add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        LIVE.remove(this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        if (tag.contains("Life")) this.entityData.set(DATA_LIFE, tag.getInt("Life"));
        else this.entityData.set(DATA_LIFE, OrdnanceConfig.get(OrdnanceConfig.SMOKE_SECONDS) * 20);
        this.entityData.set(DATA_YAW, tag.getFloat("YawRad"));
        this.entityData.set(DATA_AGE, this.age);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.age);
        tag.putInt("Life", this.life());
        tag.putFloat("YawRad", this.yawRad());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160 * 160;
    }
}
