package com.worldtraveler.explorerstools.attunement;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Vanilla's search for a structure not yet located marks every candidate it compares, not just the one it returns, and
 * doesn't have the mark saved if the chunk is otherwise unchanged. This holds the marks back until the search is over
 * (see StructureManagerMixin), then makes and saves the one that counts.
 */
public final class LocatedMarks {

    /** The candidates of the search that is running, or null. Searches run on the server thread. */
    @Nullable
    private static List<StructureStart> held;
    @Nullable
    private static Thread searching;

    private LocatedMarks() {
    }

    @Nullable
    static Pair<BlockPos, Holder<Structure>> markingOnlyTheResult(ServerLevel level, Supplier<Pair<BlockPos, Holder<Structure>>> search) {
        List<StructureStart> candidates = new ArrayList<>();
        Pair<BlockPos, Holder<Structure>> found;
        held = candidates;
        searching = Thread.currentThread();
        try {
            found = search.get();
        } finally {
            held = null;
            searching = null;
        }
        if (found != null) {
            candidates.stream().filter(start -> isAt(level, start, found)).findFirst().ifPresent(start -> {
                level.structureManager().addReference(start);
                ChunkPos chunk = start.getChunkPos();
                level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).setUnsaved(true);
            });
        }
        return found;
    }

    /** Whether this mark is one to hold back, for the search that is running. */
    public static boolean hold(StructureStart start) {
        if (held == null || searching != Thread.currentThread()) {
            return false;
        }
        held.add(start);
        return true;
    }

    private static boolean isAt(ServerLevel level, StructureStart start, Pair<BlockPos, Holder<Structure>> found) {
        return start.getStructure() == found.getSecond().value()
                && level.getChunkSource().getGeneratorState().getPlacementsForStructure(found.getSecond()).stream()
                .anyMatch(placement -> placement.getLocatePos(start.getChunkPos()).equals(found.getFirst()));
    }
}
