package io.github.connerkward.pikeshotkit.ordnance;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Smoke blocks mob sight (flag {@code smoke_pot.blocksSight}). Two hooks, both on the server:
 * (1) {@link LivingChangeTargetEvent} (fired by {@code Mob.setTarget} and by brain mobs' StartAttacking): a new target
 * whose eye-to-eye line passes through a live curtain is refused; (2) every 10 ticks, mobs within 40 blocks of a curtain
 * that hold a target behind it drop it (goal target and brain ATTACK_TARGET). Within 2.5 blocks a target is never hidden
 * (a mob in melee contact can feel you).
 */
public final class SmokeSight {
    static final double TOUCH = 2.5, REACH = 40;

    private SmokeSight() {
    }

    public static boolean hidden(LivingEntity looker, LivingEntity target) {
        if (looker.level().isClientSide || SmokeCurtainEntity.LIVE.isEmpty()) return false;
        if (looker.distanceToSqr(target) < TOUCH * TOUCH) return false;
        Vec3 a = looker.getEyePosition(), b = target.getEyePosition();
        for (SmokeCurtainEntity c : SmokeCurtainEntity.LIVE) {
            if (!c.isAlive() || c.level() != looker.level()) continue;
            if (c.distanceToSqr(looker) > REACH * REACH && c.distanceToSqr(target) > REACH * REACH) continue;
            if (c.blocks(a, b)) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity t = e.getNewAboutToBeSetTarget();
        if (t == null || !OrdnanceConfig.get(OrdnanceConfig.SMOKE_BLOCKS_SIGHT)) return;
        if (hidden(e.getEntity(), t)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        if (SmokeCurtainEntity.LIVE.isEmpty() || e.getServer().getTickCount() % 10 != 0) return;
        if (!OrdnanceConfig.get(OrdnanceConfig.SMOKE_BLOCKS_SIGHT)) return;
        List<SmokeCurtainEntity> curtains = new ArrayList<>(SmokeCurtainEntity.LIVE);
        for (SmokeCurtainEntity c : curtains) {
            if (!c.isAlive()) continue;
            for (Mob m : c.level().getEntitiesOfClass(Mob.class, new AABB(c.blockPosition()).inflate(REACH))) {
                LivingEntity t = m.getTarget();
                if (t != null && hidden(m, t)) m.setTarget(null);
                var brain = m.getBrain();
                if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
                    LivingEntity bt = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
                    if (bt != null && hidden(m, bt)) brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            }
        }
    }
}
