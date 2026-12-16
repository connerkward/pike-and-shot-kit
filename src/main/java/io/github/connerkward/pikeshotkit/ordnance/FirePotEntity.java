package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.core.OrdnanceMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fire pot (incendiary): an earthenware pot of pitch, sulphur and powder with a burning rag. Breaks on the first thing it
 * hits, sets every body in the splash alight and, if {@code placesFire} is on AND the doFireTick rule is on, lights fire on
 * open ground in a small, ragged disc ({@link OrdnanceMath#disc}, {@link OrdnanceMath#keepCell}). In the pack, Burnt
 * (burnt_basic) turns every placed vanilla fire into its own {@code burnt:firestarter} at once, so what burns after that
 * (spread, soot, smouldering planks) is Burnt's fire behaviour, as for any other fire.
 */
public class FirePotEntity extends ThrowableItemProjectile {
    public FirePotEntity(EntityType<? extends FirePotEntity> type, Level level) {
        super(type, level);
    }

    public FirePotEntity(Level level, LivingEntity thrower) {
        super(Ordnance.FIRE_POT_ENTITY.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Ordnance.FIRE_POT.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.isAlive()) { // the burning rag
            this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY() + 0.25, this.getZ(), 0, 0.01, 0);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) {
            Vec3 at = hit.getLocation();
            if (hit instanceof EntityHitResult eh) eh.getEntity().igniteForSeconds(OrdnanceConfig.get(OrdnanceConfig.FIRE_POT_BURN_SECONDS) + 2);
            BlockPos base = hit instanceof BlockHitResult bh ? bh.getBlockPos().relative(bh.getDirection()) : BlockPos.containing(at);
            splash(level, at, base, this.getOwner(), this);
            this.discard();
        }
    }

    /** The effect, also used by tests through /summon: ignite bodies, light ground fire (rule + flag permitting). */
    static int splash(ServerLevel level, Vec3 at, BlockPos base, Entity owner, Entity pot) {
        double radius = OrdnanceConfig.get(OrdnanceConfig.FIRE_POT_RADIUS);
        int burn = OrdnanceConfig.get(OrdnanceConfig.FIRE_POT_BURN_SECONDS);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_SHATTER, SoundSource.NEUTRAL, 1.0f, 0.9f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 1.0f, 0.8f);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 50, radius * 0.4, 0.3, radius * 0.4, 0.03);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 8, 0.4, 0.2, 0.4, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 14, 0.8, 0.4, 0.8, 0.02);

        for (Entity e : level.getEntities(pot, new AABB(at, at).inflate(radius, 1.5, radius),
                e -> e.isAlive() && !e.fireImmune() && e.position().distanceTo(at) <= radius + 0.5)) {
            if (e instanceof LivingEntity) e.igniteForSeconds(burn);
        }

        int placed = 0;
        boolean fireOn = OrdnanceConfig.get(OrdnanceConfig.FIRE_POT_PLACES_FIRE)
                && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        if (!fireOn) return 0;
        long seed = base.asLong() ^ level.getGameTime();
        for (int[] o : OrdnanceMath.disc(radius)) {
            if (!OrdnanceMath.keepCell(seed, o[0], o[1], 0.7)) continue;
            // the fire goes on the first open cell from 2 above to 2 below the impact height (the splash runs downhill)
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = base.offset(o[0], dy, o[1]);
                if (!level.isEmptyBlock(p)) continue;
                BlockState fire = BaseFireBlock.getState(level, p);
                if (fire.canSurvive(level, p)) {
                    level.setBlock(p, fire, 11);
                    placed++;
                    break;
                }
            }
        }
        return placed;
    }
}
