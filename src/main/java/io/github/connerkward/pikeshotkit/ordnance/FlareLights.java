package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.PikeshotKit;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Temporary light blocks for burning flares, owned per dimension and saved with the world
 * ({@code data/pikeshot_kit_flare_lights.dat}). A light goes only into plain air; every entry has an expiry game time that
 * a live flare keeps pushing forward. Each level tick, expired entries whose chunk is loaded are taken out: the block is
 * set back to air (water if the light was waterlogged meanwhile) only if it is still a light block; entries in unloaded
 * chunks wait until the chunk is loaded again. So lights are removed after a flare dies, moves on, is unloaded, or the
 * server restarts. A light block someone else placed is never touched (only positions in this map are ours).
 */
public final class FlareLights extends SavedData {
    static final String NAME = PikeshotKit.MODID + "_flare_lights";
    private final Long2LongOpenHashMap expiry = new Long2LongOpenHashMap();

    static FlareLights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FlareLights::new, FlareLights::load, null), NAME);
    }

    public int size() {
        return this.expiry.size();
    }

    /** Keep (or place) a full-strength light at {@code pos} for {@code ticks} more ticks. */
    void light(ServerLevel level, BlockPos pos, int ticks) {
        long key = pos.asLong(), until = level.getGameTime() + ticks;
        if (this.expiry.containsKey(key)) {
            if (level.getBlockState(pos).is(Blocks.LIGHT)) {
                this.expiry.put(key, until);
                return;
            }
            this.expiry.remove(key); // replaced by something else: not ours any more
        }
        if (!level.getBlockState(pos).isAir()) return;
        level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
        this.expiry.put(key, until);
        this.setDirty();
    }

    void sweep(ServerLevel level) {
        if (this.expiry.isEmpty()) return;
        long now = level.getGameTime();
        boolean changed = false;
        for (ObjectIterator<Long2LongMap.Entry> it = this.expiry.long2LongEntrySet().iterator(); it.hasNext(); ) {
            Long2LongMap.Entry e = it.next();
            if (e.getLongValue() > now) continue;
            BlockPos pos = BlockPos.of(e.getLongKey());
            if (!level.isLoaded(pos)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.is(Blocks.LIGHT)) {
                level.setBlock(pos, s.getValue(BlockStateProperties.WATERLOGGED) ? Blocks.WATER.defaultBlockState()
                        : Blocks.AIR.defaultBlockState(), 3);
            }
            it.remove();
            changed = true;
        }
        if (changed) this.setDirty();
    }

    static FlareLights load(CompoundTag tag, HolderLookup.Provider reg) {
        FlareLights f = new FlareLights();
        long[] pos = tag.getLongArray("Pos"), until = tag.getLongArray("Until");
        for (int i = 0; i < Math.min(pos.length, until.length); i++) f.expiry.put(pos[i], until[i]);
        return f;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        long[] pos = new long[this.expiry.size()], until = new long[this.expiry.size()];
        int i = 0;
        for (Long2LongMap.Entry e : this.expiry.long2LongEntrySet()) { pos[i] = e.getLongKey(); until[i++] = e.getLongValue(); }
        tag.putLongArray("Pos", pos);
        tag.putLongArray("Until", until);
        return tag;
    }

    public static final class Events {
        private Events() {
        }

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post e) {
            if (e.getLevel() instanceof ServerLevel level) of(level).sweep(level);
        }
    }
}
