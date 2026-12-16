package io.github.connerkward.pikeshotkit.core;

import java.util.List;
import java.util.function.Predicate;

/**
 * Bundle-like pouch rules, free of Minecraft types so they are unit-tested directly. A pouch holds at most
 * {@code capacity} stacks; inserting tops up a matching stack first, then takes a free slot; taking out removes the
 * most recently filled stack (as the vanilla bundle does).
 */
public final class PouchMath {
    /** How the caller's stack type behaves. */
    public interface Stacks<T> {
        boolean isEmpty(T s);
        boolean same(T a, T b);
        int count(T s);
        int max(T s);
        T withCount(T s, int count);
    }

    private PouchMath() {
    }

    /**
     * Moves as much of {@code incoming} as fits into {@code slots} (mutated). Returns how many items were taken.
     * Empty and rejected stacks take nothing.
     */
    public static <T> int insert(List<T> slots, T incoming, int capacity, Stacks<T> k, Predicate<T> accepts) {
        if (k.isEmpty(incoming) || !accepts.test(incoming)) return 0;
        int left = k.count(incoming);
        for (int i = 0; i < slots.size() && left > 0; i++) {
            T s = slots.get(i);
            if (!k.same(s, incoming)) continue;
            int room = k.max(s) - k.count(s);
            if (room <= 0) continue;
            int n = Math.min(room, left);
            slots.set(i, k.withCount(s, k.count(s) + n));
            left -= n;
        }
        if (left > 0 && slots.size() < capacity) {
            int n = Math.min(k.max(incoming), left);
            slots.add(k.withCount(incoming, n));
            left -= n;
        }
        return k.count(incoming) - left;
    }

    /** Index of the stack to take out (the last one), or -1 when the pouch is empty. */
    public static <T> int takeIndex(List<T> slots) {
        return slots.isEmpty() ? -1 : slots.size() - 1;
    }

    /**
     * The shot-pouch top-up rule: index of the pouch stack to move into the wearer's inventory, or -1. Only when the
     * wearer holds a firearm and carries none of that firearm's ammo outside the pouch.
     */
    public static <T> int refillIndex(boolean holdingFirearm, boolean inventoryHasAmmo, List<T> slots, Predicate<T> isAmmo) {
        if (!holdingFirearm || inventoryHasAmmo) return -1;
        for (int i = 0; i < slots.size(); i++) if (isAmmo.test(slots.get(i))) return i;
        return -1;
    }
}
