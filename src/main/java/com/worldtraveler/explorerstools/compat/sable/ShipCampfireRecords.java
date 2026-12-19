package com.worldtraveler.explorerstools.compat.sable;

import com.worldtraveler.explorerstools.event.CampfireRespawn;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * What explorerstools last saw of each campfire on a ship that someone set their spawn point at: where to stand beside
 * it, or nothing if it was out, broken or hemmed in. Saved per dimension.
 *
 * <p>A ship that isn't loaded can't be asked about its blocks, and Sable would otherwise wake the player at the
 * campfire's own centre whatever has become of it. But a campfire on a ship can only change while the ship is loaded,
 * so this looks again just as Sable unloads the ship (its observers are told before the blocks go), and that answer
 * holds until the ship is back.
 */
public final class ShipCampfireRecords extends SavedData {

    private static final String FILE_ID = "explorerstools_ship_campfires";
    /** Containers already being watched, so a level loaded twice isn't watched twice. */
    private static final Set<SubLevelContainer> WATCHED = Collections.newSetFromMap(new WeakHashMap<>());

    /** Campfire position (in the ship's plot) to the spot beside it, in the same plot coordinates; empty if none. */
    private final Long2ObjectOpenHashMap<Optional<Vec3>> records = new Long2ObjectOpenHashMap<>();

    private ShipCampfireRecords() {
    }

    public static ShipCampfireRecords get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ShipCampfireRecords::new, ShipCampfireRecords::load, null), FILE_ID);
    }

    /** Starts watching a level's ships as they unload. Called for every server level as it loads. */
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            watch(level);
        }
    }

    private static void watch(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && WATCHED.add(container)) {
            container.addObserver(new SubLevelObserver() {
                @Override
                public void onSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason) {
                    get(level).onShipGone(level, subLevel, reason);
                }
            });
        }
    }

    /** Looks at the campfire now, while its ship is loaded, and keeps the answer. */
    public void update(ServerLevel level, BlockPos pos) {
        watch(level);
        records.put(pos.asLong(), standSpot(level, pos));
        setDirty();
    }

    /** The last answer for this campfire: empty if never seen, else the spot beside it (or empty if it had none). */
    public Optional<Optional<Vec3>> lookup(BlockPos pos) {
        return Optional.ofNullable(records.get(pos.asLong()));
    }

    /** Where to stand beside a lit campfire that the feature counts here, in the coordinates it is stored in. */
    static Optional<Vec3> standSpot(ServerLevel level, BlockPos pos) {
        return CampfireRespawn.counts(level.getBlockState(pos), level)
                ? RespawnAnchorBlock.findStandUpPosition(EntityType.PLAYER, level, pos) : Optional.empty();
    }

    private void onShipGone(ServerLevel level, SubLevel ship, SubLevelRemovalReason reason) {
        boolean changed = false;
        for (var it = records.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var entry = it.next();
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (Sable.HELPER.getContaining(level, pos) != ship) {
                continue;
            }
            if (reason == SubLevelRemovalReason.UNLOADED) {
                entry.setValue(standSpot(level, pos));
            } else {
                // The ship itself is gone: so is the campfire, and Sable drops the spawn point on its own.
                it.remove();
            }
            changed = true;
        }
        if (changed) {
            setDirty();
        }
    }

    private static ShipCampfireRecords load(CompoundTag tag, HolderLookup.Provider registries) {
        ShipCampfireRecords data = new ShipCampfireRecords();
        for (Tag element : tag.getList("campfires", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            Optional<Vec3> stand = entry.contains("stand_x")
                    ? Optional.of(new Vec3(entry.getDouble("stand_x"), entry.getDouble("stand_y"), entry.getDouble("stand_z")))
                    : Optional.empty();
            data.records.put(entry.getLong("pos"), stand);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, Optional<Vec3>> record : records.long2ObjectEntrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", record.getKey());
            record.getValue().ifPresent(stand -> {
                entry.putDouble("stand_x", stand.x);
                entry.putDouble("stand_y", stand.y);
                entry.putDouble("stand_z", stand.z);
            });
            list.add(entry);
        }
        tag.put("campfires", list);
        return tag;
    }
}
