package io.github.connerkward.pikeshotkit.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure numbers for the thrown ordnance (grenade, fire pot, smoke pot) and the signal pistol's flare. No Minecraft types,
 * so every rule here is unit-tested (OrdnanceMathTest).
 */
public final class OrdnanceMath {
    private OrdnanceMath() {
    }

    // ------------------------------------------------------------------ fuse

    /** Fuse ticks left after {@code age} ticks of a fuse lit for {@code fuseTicks}; never below 0. */
    public static int fuseLeft(int fuseTicks, int age) {
        return Math.max(0, fuseTicks - Math.max(0, age));
    }

    /** True on the tick the charge goes off (fuse burnt down). */
    public static boolean fuseDone(int fuseTicks, int age) {
        return age >= fuseTicks;
    }

    /** Hiss cadence: the fuse hisses on the lighting tick and every {@code every} ticks after, never on the bang tick. */
    public static boolean hissNow(int fuseTicks, int age, int every) {
        if (age < 0 || age >= fuseTicks || every <= 0) return false;
        return age % every == 0;
    }

    /** Spark particles per tick: 1 early, rising to 4 in the last second (20 ticks), so the throw reads "about to go". */
    public static int sparksPerTick(int fuseLeft) {
        if (fuseLeft <= 0) return 0;
        if (fuseLeft <= 20) return 4;
        if (fuseLeft <= 40) return 2;
        return 1;
    }

    // ------------------------------------------------------------------ blast

    /** Linear falloff: {@code max} at the centre, 0 at {@code radius} and beyond. */
    public static double falloff(double distance, double radius, double max) {
        if (radius <= 0 || distance >= radius) return 0;
        return max * (1.0 - Math.max(0, distance) / radius);
    }

    /** Damage to one body: falloff times the fraction of the body the blast can see (vanilla exposure, 0..1). */
    public static double blastDamage(double distance, double radius, double maxDamage, double exposure) {
        return falloff(distance, radius, maxDamage) * clamp01(exposure);
    }

    /** Knockback speed (blocks/tick) to one body, after its explosion knockback resistance (0..1). */
    public static double blastPush(double distance, double radius, double maxPush, double exposure, double resistance) {
        return falloff(distance, radius, maxPush) * clamp01(exposure) * (1.0 - clamp01(resistance));
    }

    // ------------------------------------------------------------------ fire pot

    /** Integer column offsets (dx, dz) inside a disc of {@code radius} (centre of each cell), centre first. */
    public static List<int[]> disc(double radius) {
        List<int[]> out = new ArrayList<>();
        int r = (int) Math.ceil(radius);
        out.add(new int[]{0, 0});
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if ((dx != 0 || dz != 0) && dx * dx + dz * dz <= radius * radius) out.add(new int[]{dx, dz});
        return out;
    }

    /** Deterministic pick so a fire pot does not paint a perfect disc: keep a cell if its hash falls under the chance. */
    public static boolean keepCell(long seed, int dx, int dz, double chance) {
        long h = seed * 0x9E3779B97F4A7C15L + dx * 0xC2B2AE3D27D4EB4FL + dz * 0x165667B19E3779F9L; // splitmix64 finaliser
        h ^= h >>> 30; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 27; h *= 0x94D049BB133111EBL; h ^= h >>> 31;
        double u = (h >>> 11) * 0x1.0p-53;
        return dx == 0 && dz == 0 || u < chance;
    }

    // ------------------------------------------------------------------ smoke curtain

    /** Curtain size grows over the first {@code growTicks}, 0.25 at the burst to 1. */
    public static double curtainScale(int age, int growTicks) {
        if (growTicks <= 0 || age >= growTicks) return 1;
        return 0.25 + 0.75 * Math.max(0, age) / (double) growTicks;
    }

    /** Fraction of full particle output: full until the last {@code fadeTicks}, then linear to 0. */
    public static double curtainDensity(int age, int life, int fadeTicks) {
        if (age >= life) return 0;
        int left = life - age;
        if (fadeTicks <= 0 || left >= fadeTicks) return 1;
        return left / (double) fadeTicks;
    }

    /**
     * Does the segment a->b pass through the curtain? The curtain is a box centred at c, {@code halfW} along its length,
     * {@code halfH} up and down, {@code halfD} thick, turned {@code yawRad} about the vertical (yaw 0 = the curtain's
     * length runs along x, i.e. it faces a throw along z). Slab test in the box's own frame.
     */
    public static boolean segmentHitsCurtain(double ax, double ay, double az, double bx, double by, double bz,
                                             double cx, double cy, double cz, double yawRad,
                                             double halfW, double halfH, double halfD) {
        double cos = Math.cos(yawRad), sin = Math.sin(yawRad);
        // to local: rotate by -yaw
        double lax = (ax - cx) * cos + (az - cz) * sin, laz = -(ax - cx) * sin + (az - cz) * cos, lay = ay - cy;
        double lbx = (bx - cx) * cos + (bz - cz) * sin, lbz = -(bx - cx) * sin + (bz - cz) * cos, lby = by - cy;
        double[] p0 = {lax, lay, laz}, d = {lbx - lax, lby - lay, lbz - laz}, h = {halfW, halfH, halfD};
        double t0 = 0, t1 = 1;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (p0[i] < -h[i] || p0[i] > h[i]) return false;
            } else {
                double ta = (-h[i] - p0[i]) / d[i], tb = (h[i] - p0[i]) / d[i];
                if (ta > tb) { double s = ta; ta = tb; tb = s; }
                t0 = Math.max(t0, ta);
                t1 = Math.min(t1, tb);
                if (t0 > t1) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ flare

    /**
     * Vertical speed of a burning star next tick: ordinary gravity while it climbs, then a slow, capped fall (it drifts
     * down rather than drops). Units blocks/tick, up positive.
     */
    public static double flareVy(double vy, double gravity, double driftAccel, double maxFall) {
        if (vy > 0) return vy - gravity;
        return Math.max(vy - driftAccel, -maxFall);
    }

    /** Apex height above the muzzle for a vertical launch speed under constant gravity per tick (discrete sum). */
    public static double apex(double vy, double gravity) {
        double h = 0;
        while (vy > 0) { h += vy; vy -= gravity; }
        return h;
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }
}
