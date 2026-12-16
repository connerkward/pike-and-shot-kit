package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.core.OrdnanceMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A burning signal star from the signal pistol. Climbs under normal gravity, then drifts down slowly
 * ({@link OrdnanceMath#flareVy}) for {@code signal_pistol.burnSeconds}. While it burns it lights the air around itself
 * and five spots just above the ground under it (centre and a ring 7 out) with temporary light blocks ({@link FlareLights}, flag
 * {@code signal_pistol.lights}), and clients draw sparks and smoke as always-visible particles so it reads from far off.
 * Water puts it out.
 */
public class FlareEntity extends Projectile implements ItemSupplier {
    static final double GRAVITY = 0.04, DRIFT = 0.004, MAX_FALL = 0.07, GROUND_SCAN = 48;

    private int life = 700;
    private int age;
    private BlockPos lastBlock;
    private final java.util.List<BlockPos> groundLights = new java.util.ArrayList<>();

    public FlareEntity(EntityType<? extends FlareEntity> type, Level level) {
        super(type, level);
    }

    public FlareEntity(Level level, LivingEntity shooter) {
        this(Ordnance.FLARE.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.15, shooter.getZ());
        this.life = OrdnanceConfig.get(OrdnanceConfig.FLARE_SECONDS) * 20;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(Ordnance.SIGNAL_STAR.get());
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = this.getDeltaMovement();
        double vy = this.onGround() ? 0 : OrdnanceMath.flareVy(v.y, GRAVITY, DRIFT, MAX_FALL);
        double drag = v.y > 0 ? 0.99 : 0.96;
        v = new Vec3(v.x * drag, vy, v.z * drag);
        this.setDeltaMovement(v); // move() leaves the motion as is unless it collides
        this.move(MoverType.SELF, v);
        Vec3 after = this.getDeltaMovement();
        if (this.onGround()) after = Vec3.ZERO;
        this.setDeltaMovement(after);
        this.updateRotation();
        if (this.level().isClientSide) {
            this.clientEffects();
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.isInWater()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8f, 1.2f);
            this.discard();
            return;
        }
        if (++this.age >= this.life) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.4f, 1.8f);
            this.discard();
            return;
        }
        if (this.age % 30 == 1) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.NEUTRAL, 1.5f, 1.4f);
        }
        if (OrdnanceConfig.get(OrdnanceConfig.FLARE_LIGHTS)) this.lights(level);
    }

    /** Ground light columns: under the star, plus a ring 7 out once it is high enough, so the lit patch is wide. */
    static final int[][] RING = {{0, 0}, {7, 0}, {-7, 0}, {0, 7}, {0, -7}};

    private void lights(ServerLevel level) {
        BlockPos here = this.blockPosition();
        if (!here.equals(this.lastBlock)) {
            this.lastBlock = here;
            this.groundLights.clear();
            for (int[] o : RING) {
                BlockPos g = groundLight(level, here.offset(o[0], 0, o[1]), here.getY());
                if (g == null) continue;
                if (o[0] != 0 || o[1] != 0) { if (here.getY() - g.getY() < 6) continue; } // low star: centre only
                this.groundLights.add(g);
            }
        }
        FlareLights lights = FlareLights.of(level);
        lights.light(level, here, 6);
        for (BlockPos g : this.groundLights) lights.light(level, g, 6);
    }

    /** First non-open block below {@code top} (within GROUND_SCAN): the open cell 2 above it, else 1 above, else none. */
    private static BlockPos groundLight(ServerLevel level, BlockPos top, int maxY) {
        for (int dy = 1; dy <= GROUND_SCAN; dy++) {
            BlockPos p = top.below(dy);
            if (!level.isInWorldBounds(p)) return null;
            if (!open(level.getBlockState(p))) { // ground (or a roof, water, leaves)
                BlockPos two = p.above(2), one = p.above();
                return two.getY() < maxY && open(level.getBlockState(two)) ? two
                        : one.getY() < maxY && open(level.getBlockState(one)) ? one : null;
            }
        }
        return null;
    }

    /** Air, or a light block (ours from an earlier tick: the scan must see through it, not stand on it). */
    private static boolean open(BlockState s) {
        return s.isAir() || s.is(Blocks.LIGHT);
    }

    private void clientEffects() {
        Level level = this.level();
        double x = this.getX(), y = this.getY() + 0.1, z = this.getZ();
        for (int i = 0; i < 2; i++) {
            level.addAlwaysVisibleParticle(ParticleTypes.FIREWORK, true, x, y, z,
                    (this.random.nextDouble() - 0.5) * 0.08, -0.02 - this.random.nextDouble() * 0.05, (this.random.nextDouble() - 0.5) * 0.08);
        }
        level.addAlwaysVisibleParticle(ParticleTypes.FLAME, true, x, y, z, 0, 0.005, 0);
        if (this.tickCount % 3 == 0) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y + 0.2, z, 0, 0.01, 0);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 512 * 512;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", this.life);
        tag.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.life = tag.contains("Life") ? tag.getInt("Life") : OrdnanceConfig.get(OrdnanceConfig.FLARE_SECONDS) * 20;
        this.age = tag.getInt("Age");
    }
}
