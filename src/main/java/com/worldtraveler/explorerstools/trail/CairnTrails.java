package com.worldtraveler.explorerstools.trail;

import com.mojang.serialization.Codec;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** Every trail in one dimension, by its (lower-case) name. Saved apart from the cairns, so a trail runs on through unloaded chunks. */
public final class CairnTrails extends SavedData {

    private static final String FILE = ExplorersTools.MOD_ID + "_trails";
    private static final String TRAILS = "trails";
    private static final Codec<Map<String, TrailGraph>> CODEC = Codec.unboundedMap(Codec.STRING, TrailGraph.CODEC);
    private static final Factory<CairnTrails> FACTORY = new Factory<>(CairnTrails::new, CairnTrails::load);

    private final Map<String, TrailGraph> trails = new HashMap<>();
    /** Goes up with every change, so players are only sent a trail that differs from what they have. */
    private int revision;

    public static CairnTrails of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    private static CairnTrails load(CompoundTag tag, HolderLookup.Provider registries) {
        CairnTrails loaded = new CairnTrails();
        CODEC.parse(NbtOps.INSTANCE, tag.get(TRAILS)).resultOrPartial(ExplorersTools.LOGGER::error).ifPresent(loaded.trails::putAll);
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CODEC.encodeStart(NbtOps.INSTANCE, trails).resultOrPartial(ExplorersTools.LOGGER::error).ifPresent(saved -> tag.put(TRAILS, saved));
        return tag;
    }

    @Nullable
    public TrailGraph get(String name) {
        return trails.get(name);
    }

    public TrailGraph getOrCreate(String name) {
        return trails.computeIfAbsent(name, key -> new TrailGraph());
    }

    public int revision() {
        return revision;
    }

    public void changed() {
        revision++;
        setDirty();
    }

    public boolean leave(String name, BlockPos cairn) {
        TrailGraph trail = trails.get(name);
        if (trail == null || !trail.remove(cairn)) {
            return false;
        }
        if (trail.isEmpty()) {
            trails.remove(name);
        }
        changed();
        return true;
    }

    private void leaveAll(BlockPos cairn) {
        for (String name : trails.keySet().toArray(String[]::new)) {
            leave(name, cairn);
        }
    }

    /** After a stone was taken: a cairn now too short to mark a trail leaves every trail it was on. */
    public static void recheck(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel && level.getBlockState(pos).getBlock() instanceof CairnBlock) {
            BlockPos bottom = CairnBlock.bottom(level, pos);
            if (CairnBlock.height(level, bottom) < ServerConfig.CAIRN_MIN_STONES.get()) {
                of(serverLevel).leaveAll(bottom);
            }
        }
    }

    /** After a whole cairn block went. */
    public static void removed(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            of(serverLevel).leaveAll(pos);
            recheck(level, pos.below());
        }
    }
}
