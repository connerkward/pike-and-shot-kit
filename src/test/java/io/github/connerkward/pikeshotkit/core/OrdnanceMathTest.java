package io.github.connerkward.pikeshotkit.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrdnanceMathTest {
    @Test
    void fuseBurnsDownAndGoesOffExactlyOnce() {
        int fuse = 70, bangs = 0, firstBang = -1;
        for (int age = 0; age <= 80; age++) {
            if (OrdnanceMath.fuseDone(fuse, age) && firstBang < 0) { firstBang = age; bangs++; }
        }
        assertEquals(70, firstBang); // 3.5 s at 20 tps
        assertEquals(1, bangs);
        assertEquals(70, OrdnanceMath.fuseLeft(fuse, 0));
        assertEquals(1, OrdnanceMath.fuseLeft(fuse, 69));
        assertEquals(0, OrdnanceMath.fuseLeft(fuse, 500));
        assertEquals(70, OrdnanceMath.fuseLeft(fuse, -5));
    }

    @Test
    void hissOnLightingAndEvery25TicksButNotOnTheBang() {
        int n = 0;
        for (int age = 0; age < 100; age++) if (OrdnanceMath.hissNow(75, age, 25)) n++;
        assertEquals(3, n); // 0, 25, 50 (75 = the bang)
        assertTrue(OrdnanceMath.hissNow(70, 0, 25));
        assertFalse(OrdnanceMath.hissNow(70, 70, 25));
        assertFalse(OrdnanceMath.hissNow(70, 5, 0));
    }

    @Test
    void sparksQuickenNearTheEnd() {
        assertEquals(1, OrdnanceMath.sparksPerTick(70));
        assertEquals(2, OrdnanceMath.sparksPerTick(40));
        assertEquals(4, OrdnanceMath.sparksPerTick(20));
        assertEquals(4, OrdnanceMath.sparksPerTick(1));
        assertEquals(0, OrdnanceMath.sparksPerTick(0));
    }

    @Test
    void blastFallsOffLinearlyAndRespectsCoverAndResistance() {
        assertEquals(16.0, OrdnanceMath.blastDamage(0, 4, 16, 1), 1e-9);
        assertEquals(8.0, OrdnanceMath.blastDamage(2, 4, 16, 1), 1e-9);
        assertEquals(0.0, OrdnanceMath.blastDamage(4, 4, 16, 1), 1e-9);
        assertEquals(0.0, OrdnanceMath.blastDamage(9, 4, 16, 1), 1e-9);
        assertEquals(4.0, OrdnanceMath.blastDamage(2, 4, 16, 0.5), 1e-9);
        assertEquals(0.0, OrdnanceMath.blastDamage(1, 4, 16, 0), 1e-9);
        assertEquals(0.6, OrdnanceMath.blastPush(2, 4, 1.2, 1, 0), 1e-9);
        assertEquals(0.0, OrdnanceMath.blastPush(2, 4, 1.2, 1, 1), 1e-9);
        assertEquals(0.0, OrdnanceMath.falloff(1, 0, 10), 1e-9);
    }

    @Test
    void discHoldsCellsInsideTheRadiusCentreFirst() {
        List<int[]> d = OrdnanceMath.disc(2.5);
        assertEquals(0, d.get(0)[0]);
        assertEquals(0, d.get(0)[1]);
        // r = 2.5: |dx|,|dz| <= 2 with dx^2+dz^2 <= 6.25 -> 21 cells (5x5 minus 4 corners)
        assertEquals(21, d.size());
        for (int[] o : d) assertTrue(o[0] * o[0] + o[1] * o[1] <= 6.25);
        assertEquals(1, OrdnanceMath.disc(0.5).size());
        assertEquals(5, OrdnanceMath.disc(1.0).size());
    }

    @Test
    void raggedEdgeKeepsTheCentreAndRoughlyTheChance() {
        int kept = 0, total = 0;
        for (long seed = 0; seed < 50; seed++) {
            assertTrue(OrdnanceMath.keepCell(seed, 0, 0, 0.0));
            for (int[] o : OrdnanceMath.disc(2.5)) {
                if (o[0] == 0 && o[1] == 0) continue;
                total++;
                if (OrdnanceMath.keepCell(seed, o[0], o[1], 0.7)) kept++;
            }
        }
        double f = kept / (double) total;
        assertTrue(f > 0.6 && f < 0.8, "kept fraction " + f);
        assertEquals(OrdnanceMath.keepCell(7, 1, 2, 0.7), OrdnanceMath.keepCell(7, 1, 2, 0.7));
    }

    @Test
    void curtainGrowsThenThins() {
        assertEquals(0.25, OrdnanceMath.curtainScale(0, 40), 1e-9);
        assertEquals(0.625, OrdnanceMath.curtainScale(20, 40), 1e-9);
        assertEquals(1.0, OrdnanceMath.curtainScale(40, 40), 1e-9);
        assertEquals(1.0, OrdnanceMath.curtainDensity(100, 600, 100), 1e-9);
        assertEquals(0.5, OrdnanceMath.curtainDensity(550, 600, 100), 1e-9);
        assertEquals(0.0, OrdnanceMath.curtainDensity(600, 600, 100), 1e-9);
    }

    @Test
    void lineThroughTheCurtainIsBlockedLineAroundItIsNot() {
        // curtain at origin, yaw 0: 10 long along x, 4 high, 2.5 thick along z
        double hw = 5, hh = 2, hd = 1.25;
        assertTrue(OrdnanceMath.segmentHitsCurtain(0, 0, -10, 0, 0, 10, 0, 0, 0, 0, hw, hh, hd)); // straight through
        assertTrue(OrdnanceMath.segmentHitsCurtain(4, 1, -10, -4, 1, 10, 0, 0, 0, 0, hw, hh, hd)); // diagonal through
        assertFalse(OrdnanceMath.segmentHitsCurtain(7, 0, -10, 7, 0, 10, 0, 0, 0, 0, hw, hh, hd)); // past the end
        assertFalse(OrdnanceMath.segmentHitsCurtain(0, 3, -10, 0, 3, 10, 0, 0, 0, 0, hw, hh, hd)); // over the top
        assertFalse(OrdnanceMath.segmentHitsCurtain(0, 0, -10, 0, 0, -3, 0, 0, 0, 0, hw, hh, hd)); // stops short
        assertTrue(OrdnanceMath.segmentHitsCurtain(0, 0, -10, 0, 0, 0, 0, 0, 0, 0, hw, hh, hd));  // target inside
        assertFalse(OrdnanceMath.segmentHitsCurtain(-10, 0, 0, -6, 0, 0, 0, 0, 0, 0, hw, hh, hd)); // along it, outside
        // turned 90 degrees: now long along z, thin along x
        double q = Math.PI / 2;
        assertTrue(OrdnanceMath.segmentHitsCurtain(-10, 0, 4, 10, 0, 4, 0, 0, 0, q, hw, hh, hd));
        assertFalse(OrdnanceMath.segmentHitsCurtain(0, 0, -10, 0, 0, -6, 0, 0, 0, q, hw, hh, hd));
        assertFalse(OrdnanceMath.segmentHitsCurtain(-10, 0, 6, 10, 0, 6, 0, 0, 0, q, hw, hh, hd));
        // offset centre
        assertTrue(OrdnanceMath.segmentHitsCurtain(100, 64, 90, 100, 64, 110, 100, 64, 100, 0, hw, hh, hd));
    }

    @Test
    void flareClimbsThenDriftsDownSlowly() {
        double vy = 2.0;
        int ticks = 0;
        double y = 0, top = 0;
        while (ticks < 700) {
            vy = OrdnanceMath.flareVy(vy, 0.04, 0.004, 0.07);
            y += vy;
            top = Math.max(top, y);
            ticks++;
        }
        assertTrue(top > 45 && top < 55, "apex " + top);
        assertEquals(-0.07, vy, 1e-12); // capped slow fall
        assertTrue(y > -5, "35 s of burn ends near launch height, not far below it: " + y);
        assertEquals(51.0, OrdnanceMath.apex(2.0, 0.04), 1.0);
    }
}
