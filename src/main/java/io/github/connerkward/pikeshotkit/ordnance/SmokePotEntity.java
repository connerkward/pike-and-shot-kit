package io.github.connerkward.pikeshotkit.ordnance;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Smoke pot: breaks where it lands and leaves a {@link SmokeCurtainEntity} standing across the line of the throw. */
public class SmokePotEntity extends ThrowableItemProjectile {
    public SmokePotEntity(EntityType<? extends SmokePotEntity> type, Level level) {
        super(type, level);
    }

    public SmokePotEntity(Level level, LivingEntity thrower) {
        super(Ordnance.SMOKE_POT_ENTITY.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Ordnance.SMOKE_POT.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.isAlive() && this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.2, this.getZ(), 0, 0.01, 0);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level) {
            Vec3 v = this.getDeltaMovement();
            Vec3 at = hit.getLocation();
            if (hit instanceof BlockHitResult bh) at = at.add(Vec3.atLowerCornerOf(bh.getDirection().getNormal()).scale(0.3));
            double len = Math.hypot(v.x, v.z);
            double fx = len < 1e-4 ? 0 : v.x / len, fz = len < 1e-4 ? 1 : v.z / len;
            float yawRad = (float) Math.atan2(fx, -fz); // the curtain's length runs across the throw
            level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_SHATTER, SoundSource.NEUTRAL, 0.9f, 1.1f);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0f, 0.5f);
            SmokeCurtainEntity.spawn(level, at, yawRad, this.getOwner());
            this.discard();
        }
    }
}
