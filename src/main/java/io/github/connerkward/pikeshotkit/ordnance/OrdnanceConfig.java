package io.github.connerkward.pikeshotkit.ordnance;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config {@code tradewind_pike_and_shot-server.toml} (per world: serverconfig/). */
public final class OrdnanceConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue GRENADE_FUSE_TICKS;
    public static final ModConfigSpec.DoubleValue GRENADE_DAMAGE;
    public static final ModConfigSpec.DoubleValue GRENADE_RADIUS;
    public static final ModConfigSpec.DoubleValue GRENADE_PUSH;
    public static final ModConfigSpec.BooleanValue GRENADE_BREAKS_BLOCKS;
    public static final ModConfigSpec.BooleanValue FIRE_POT_PLACES_FIRE;
    public static final ModConfigSpec.DoubleValue FIRE_POT_RADIUS;
    public static final ModConfigSpec.IntValue FIRE_POT_BURN_SECONDS;
    public static final ModConfigSpec.IntValue SMOKE_SECONDS;
    public static final ModConfigSpec.BooleanValue SMOKE_BLOCKS_SIGHT;
    public static final ModConfigSpec.IntValue FLARE_SECONDS;
    public static final ModConfigSpec.BooleanValue FLARE_LIGHTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("grenade");
        GRENADE_FUSE_TICKS = b.comment("Fuse length in ticks from the throw (20 = 1 s).").defineInRange("fuseTicks", 70, 20, 200);
        GRENADE_DAMAGE = b.comment("Damage at the centre of the blast (falls linearly to 0 at the radius; reduced by cover).")
                .defineInRange("damage", 16.0, 0.0, 100.0);
        GRENADE_RADIUS = b.comment("Blast radius in blocks.").defineInRange("radius", 4.0, 1.0, 12.0);
        GRENADE_PUSH = b.comment("Knockback at the centre, blocks/tick.").defineInRange("knockback", 1.2, 0.0, 4.0);
        GRENADE_BREAKS_BLOCKS = b.comment("Terrain damage (a small TNT-rules blast, power 2). Off by default: no pack ruling allows",
                "grenade terrain damage (only the handgonne rocket has one, DECISIONS 2026-12-08).").define("breaksBlocks", false);
        b.pop();
        b.push("fire_pot");
        FIRE_POT_PLACES_FIRE = b.comment("Place fire blocks where the pot breaks. Also needs the doFireTick game rule on",
                "(with it off fire never burns out). Entities are set alight either way.").define("placesFire", true);
        FIRE_POT_RADIUS = b.comment("Radius of the fire splash in blocks.").defineInRange("radius", 2.5, 0.5, 6.0);
        FIRE_POT_BURN_SECONDS = b.comment("Seconds an entity in the splash burns.").defineInRange("burnSeconds", 6, 1, 30);
        b.pop();
        b.push("smoke_pot");
        SMOKE_SECONDS = b.comment("How long the smoke curtain stands, seconds.").defineInRange("seconds", 30, 5, 120);
        SMOKE_BLOCKS_SIGHT = b.comment("Mobs cannot take a target through the curtain and drop a target they lose behind it.")
                .define("blocksSight", true);
        b.pop();
        b.push("signal_pistol");
        FLARE_SECONDS = b.comment("Burn time of a signal star, seconds.").defineInRange("burnSeconds", 35, 5, 120);
        FLARE_LIGHTS = b.comment("Light the ground under a burning star with temporary light blocks (placed only in air,",
                "removed within a few ticks of the star moving or burning out, also after a restart).").define("lights", true);
        b.pop();
        SPEC = b.build();
    }

    private OrdnanceConfig() {
    }

    /** Safe read before the config loads (e.g. a /summon during startup): falls back to the default. */
    static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }
}
