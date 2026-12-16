package io.github.connerkward.pikeshotkit.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PouchMathTest {
    record S(String id, int count, int max) {}

    static final PouchMath.Stacks<S> K = new PouchMath.Stacks<>() {
        public boolean isEmpty(S s) { return s.count() <= 0; }
        public boolean same(S a, S b) { return a.id().equals(b.id()); }
        public int count(S s) { return s.count(); }
        public int max(S s) { return s.max(); }
        public S withCount(S s, int c) { return new S(s.id(), c, s.max()); }
    };

    @Test
    void topsUpMatchingStackBeforeTakingANewSlot() {
        List<S> p = new ArrayList<>(List.of(new S("ball", 10, 16)));
        assertEquals(10, PouchMath.insert(p, new S("ball", 10, 16), 2, K, s -> true));
        assertEquals(List.of(new S("ball", 16, 16), new S("ball", 4, 16)), p);
    }

    @Test
    void fullPouchTakesOnlyWhatFits() {
        List<S> p = new ArrayList<>(List.of(new S("ball", 15, 16), new S("powder", 64, 64)));
        assertEquals(1, PouchMath.insert(p, new S("ball", 5, 16), 2, K, s -> true));
        assertEquals(0, PouchMath.insert(p, new S("emerald", 1, 64), 2, K, s -> true));
        assertEquals(16, p.get(0).count());
    }

    @Test
    void purseHasOneSlot() {
        List<S> p = new ArrayList<>();
        assertEquals(64, PouchMath.insert(p, new S("emerald", 64, 64), 1, K, s -> true));
        assertEquals(0, PouchMath.insert(p, new S("gold", 3, 64), 1, K, s -> true));
        assertEquals(1, p.size());
    }

    @Test
    void rejectedAndEmptyStacksAreNotTaken() {
        List<S> p = new ArrayList<>();
        assertEquals(0, PouchMath.insert(p, new S("pouch", 1, 1), 2, K, s -> !s.id().equals("pouch")));
        assertEquals(0, PouchMath.insert(p, new S("ball", 0, 16), 2, K, s -> true));
        assertEquals(0, p.size());
    }

    @Test
    void takesTheLastStackOut() {
        assertEquals(-1, PouchMath.takeIndex(List.of()));
        assertEquals(1, PouchMath.takeIndex(List.of(new S("a", 1, 1), new S("b", 1, 1))));
    }

    @Test
    void refillsOnlyWhenHoldingAGunWithNoAmmoLeft() {
        List<S> p = List.of(new S("emerald", 3, 64), new S("ball", 8, 16));
        assertEquals(1, PouchMath.refillIndex(true, false, p, s -> s.id().equals("ball")));
        assertEquals(-1, PouchMath.refillIndex(true, true, p, s -> s.id().equals("ball")));
        assertEquals(-1, PouchMath.refillIndex(false, false, p, s -> s.id().equals("ball")));
        assertEquals(-1, PouchMath.refillIndex(true, false, List.of(new S("emerald", 3, 64)), s -> s.id().equals("ball")));
    }
}
