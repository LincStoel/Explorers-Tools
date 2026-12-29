package com.worldtraveler.explorerstools.compat.roadweaver;

import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import com.worldtraveler.explorerstools.cairn.CairnStone;
import com.worldtraveler.explorerstools.cairn.SmallStoneItem;
import com.worldtraveler.explorerstools.cairn.StoneSize;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.trail.CairnTrails;
import com.worldtraveler.explorerstools.trail.TrailGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.shiroha233.roadweaver.config.ConfigService;
import net.shiroha233.roadweaver.config.ModConfig;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;
import net.shiroha233.roadweaver.core.model.RoadSpan;
import net.shiroha233.roadweaver.core.model.SpanType;
import net.shiroha233.roadweaver.persistence.files.RoadFileStorage;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Where a RoadWeaver road stops at water and goes on across it, a cairn on each bank, linked on the "Crossings" trail.
 * Only called when RoadWeaver is loaded.
 *
 * <p>The banks can be far apart, so each is built once its own chunk is new and done generating, and the second one links
 * them: a bank's cairn is the one on the trail near where the road stops. If the ground to look at next hasn't loaded, the
 * bank is remembered with the trails, and tried again once it has.
 */
public final class CrossingCairns {

    /** How far a bank's cairn can be from the end of the road there. */
    private static final int BANK_RANGE = 14;
    private static final int STEPS_BACK = 10;
    /** How far above or below the road it can stand. Above allows for a road cut into a slope. */
    private static final int MAX_ABOVE = 5;
    private static final int MAX_BELOW = 2;
    private static final int STONE_SEARCH = 48;
    /** A new chunk isn't always usable on the tick it loads. */
    private static final int MAX_WAIT_TICKS = 100;
    private static final int RETRY_INTERVAL = 20;
    private static final List<StoneSize> STONES = List.of(StoneSize.LARGE, StoneSize.LARGE, StoneSize.MEDIUM, StoneSize.MEDIUM,
            StoneSize.MEDIUM, StoneSize.SMALL);

    /** New chunks, and how many ticks each has waited. Only touched on the server thread. */
    private static final Map<Long, Integer> NEW_CHUNKS = new LinkedHashMap<>();
    /** The chunk each unfinished bank was last found to need. Only touched on the server thread. */
    private static final Map<BlockPos, ChunkPos> MISSING = new HashMap<>();

    /** A place for a cairn, or a chunk that has to load before one can be chosen, or neither. */
    private record Spot(@Nullable BlockPos pos, @Nullable ChunkPos missing) {
        static final Spot NONE = new Spot(null, null);
    }

    private CrossingCairns() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, CrossingCairns::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, CrossingCairns::onLevelTick);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            NEW_CHUNKS.clear();
            MISSING.clear();
        });
    }

    /** Blocks can't be placed from this event, so the chunk waits for the next tick. */
    private static void onChunkLoad(ChunkEvent.Load event) {
        // RoadWeaver only builds in the Overworld.
        if (event.isNewChunk() && event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && Feature.CAIRNS.isEnabled() && ServerConfig.CAIRN_ROAD_CROSSINGS.get()) {
            NEW_CHUNKS.put(event.getChunk().getPos().toLong(), 0);
        }
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (level.getGameTime() % RETRY_INTERVAL == 0 && Feature.CAIRNS.isEnabled() && ServerConfig.CAIRN_ROAD_CROSSINGS.get()) {
            retry(level);
        }
        if (NEW_CHUNKS.isEmpty()) {
            return;
        }
        List<ChunkPos> ready = new ArrayList<>();
        for (Iterator<Map.Entry<Long, Integer>> waiting = NEW_CHUNKS.entrySet().iterator(); waiting.hasNext(); ) {
            Map.Entry<Long, Integer> entry = waiting.next();
            ChunkPos chunk = new ChunkPos(entry.getKey());
            if (isLoaded(level, chunk)) {
                ready.add(chunk);
                waiting.remove();
            } else if (entry.setValue(entry.getValue() + 1) >= MAX_WAIT_TICKS) {
                waiting.remove();
            }
        }
        for (ChunkPos chunk : ready) {
            for (RoadData road : RoadFileStorage.queryChunk(level, chunk)) {
                mark(level, road, bank -> new ChunkPos(bank).equals(chunk));
            }
        }
    }

    /** The unfinished banks whose missing ground may have loaded since. */
    private static void retry(ServerLevel level) {
        CairnTrails trails = CairnTrails.of(level);
        for (BlockPos bank : trails.unfinishedBanks()) {
            ChunkPos chunk = new ChunkPos(bank);
            ChunkPos missing = MISSING.get(bank);
            if (!isLoaded(level, chunk) || missing != null && !isLoaded(level, missing)) {
                continue;
            }
            // It goes back on the list if more is missing.
            trails.setBankUnfinished(bank, false);
            MISSING.remove(bank);
            for (RoadData road : RoadFileStorage.queryChunk(level, chunk)) {
                mark(level, road, bank::equals);
            }
        }
    }

    private static boolean isLoaded(ServerLevel level, ChunkPos chunk) {
        return level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
    }

    /** Builds the cairns of these banks of the road. */
    private static void mark(ServerLevel level, RoadData road, Predicate<BlockPos> banks) {
        List<RoadSegmentPlacement> segments = road.roadSegmentList();
        List<BlockPos> middles = segments.stream().map(RoadSegmentPlacement::middlePos).toList();
        for (Crossings.Crossing crossing : Crossings.find(middles, open(road, middles), ServerConfig.CAIRN_ROAD_CROSSING_MIN_WIDTH.get())) {
            BlockPos near = middles.get(crossing.near());
            BlockPos far = middles.get(crossing.far());
            if (banks.test(near)) {
                markBank(level, road, middles, crossing.near(), -1, far);
            }
            if (banks.test(far)) {
                markBank(level, road, middles, crossing.far(), 1, near);
            }
        }
    }

    /** Which points of the road have none built: Better RoadWeaver Slopes empties them, RoadWeaver skips long bridges. */
    private static boolean[] open(RoadData road, List<BlockPos> middles) {
        List<RoadSegmentPlacement> segments = road.roadSegmentList();
        boolean[] open = new boolean[segments.size()];
        for (int i = 0; i < open.length; i++) {
            open[i] = segments.get(i).positions().isEmpty();
        }
        ModConfig config = ConfigService.get();
        // Buoys mark the way across already. With bridges off in RoadWeaver itself, the road runs on over the water.
        if (!config.bridgeEnabled() || config.bridgeUseBuoysInstead()) {
            return open;
        }
        Map<BlockPos, Integer> indexes = new HashMap<>();
        for (int i = 0; i < middles.size(); i++) {
            indexes.put(middles.get(i), i);
        }
        List<int[]> bridges = new ArrayList<>();
        for (RoadSpan span : road.spans()) {
            Integer start = indexes.get(span.start());
            Integer end = indexes.get(span.end());
            if (span.type() == SpanType.BRIDGE && start != null && end != null) {
                bridges.add(new int[]{Math.min(start, end), Math.max(start, end)});
            }
        }
        Crossings.markUnbridged(middles, bridges, Math.max(1, config.bridgeMergeGap()), Math.max(1, config.bridgeMinLength()),
                config.bridgeMaxLengthBlocks(), open);
        return open;
    }

    /** {@code inland} is the way along the road that leads away from the water: 1 or -1. */
    private static void markBank(ServerLevel level, RoadData road, List<BlockPos> middles, int bank, int inland, BlockPos otherBank) {
        CairnTrails trails = CairnTrails.of(level);
        TrailGraph trail = trails.get(CairnTrails.CROSSINGS);
        // Roads share banks, and a small island can be the bank of two crossings.
        BlockPos cairn = trail == null ? null : trail.nearest(middles.get(bank), BANK_RANGE, null);
        if (cairn == null) {
            Spot spot = findSpot(level, road, middles, bank, inland);
            if (spot.missing() != null) {
                trails.setBankUnfinished(middles.get(bank), true);
                MISSING.put(middles.get(bank).immutable(), spot.missing());
            }
            cairn = spot.pos();
            if (cairn == null) {
                return;
            }
            build(level, cairn);
            trail = trails.getOrCreate(CairnTrails.CROSSINGS, CairnTrails.CROSSINGS_TITLE);
            trail.joinAlone(cairn);
        }
        BlockPos other = trail.nearest(otherBank, BANK_RANGE, cairn);
        if (other != null) {
            trail.link(cairn, other);
        }
        trails.changed();
    }

    // --- Where it stands

    /** Beside the road, as near the water as there is dry ground for it. */
    private static Spot findSpot(ServerLevel level, RoadData road, List<BlockPos> middles, int bank, int inland) {
        int halfRoad = Math.max(1, road.width() / 2);
        for (int step = 0; step <= STEPS_BACK; step++) {
            int at = bank + step * inland;
            if (at < 1 || at >= middles.size() - 1) {
                return Spot.NONE;
            }
            BlockPos before = middles.get(at - 1);
            BlockPos after = middles.get(at + 1);
            double dx = after.getX() - before.getX();
            double dz = after.getZ() - before.getZ();
            double length = Math.sqrt(dx * dx + dz * dz);
            if (length == 0) {
                continue;
            }
            BlockPos middle = middles.get(at);
            int roadY = road.targetY().size() == middles.size() ? road.targetY().get(at) : middle.getY();
            for (int side = -1; side <= 1; side += 2) {
                int x = middle.getX() + (int) Math.round(-dz / length * side * (halfRoad + 2));
                int z = middle.getZ() + (int) Math.round(dx / length * side * (halfRoad + 2));
                ChunkPos chunk = new ChunkPos(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                if (!isLoaded(level, chunk)) {
                    return new Spot(null, chunk);
                }
                BlockPos spot = spotAt(level, x, z, roadY);
                if (spot != null && !isOnRoad(middles, at, spot, halfRoad)) {
                    return new Spot(spot, null);
                }
            }
        }
        return Spot.NONE;
    }

    @Nullable
    private static BlockPos spotAt(ServerLevel level, int x, int z, int roadY) {
        BlockPos spot = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        BlockState ground = level.getBlockState(spot.below());
        // A full block, so not a lantern post, and near the road's height, so not over or under a cliff.
        int above = spot.getY() - roadY;
        return above <= MAX_ABOVE && above >= -MAX_BELOW && ground.isCollisionShapeFullBlock(level, spot.below()) && !ground.is(BlockTags.LOGS)
                && isFree(level, spot) && isFree(level, spot.above()) ? spot : null;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /** Roads bend, so beside one point can be on another. */
    private static boolean isOnRoad(List<BlockPos> middles, int at, BlockPos spot, int halfRoad) {
        for (int i = Math.max(0, at - BANK_RANGE); i <= Math.min(middles.size() - 1, at + BANK_RANGE); i++) {
            if (Crossings.horizontalSqr(middles.get(i), spot) <= halfRoad * halfRoad) {
                return true;
            }
        }
        return false;
    }

    // --- What it is made of

    private static void build(ServerLevel level, BlockPos pos) {
        ResourceLocation source = localStone(level, pos);
        RandomSource random = level.getRandom();
        CairnBlock.build(level, pos, STONES.stream()
                .map(size -> new CairnStone(source, size, random.nextFloat() * 360, random.nextFloat())).toList());
    }

    /** The first stone below the ground here, so that a cairn looks like it was built from what lay around. */
    private static ResourceLocation localStone(ServerLevel level, BlockPos pos) {
        for (BlockPos below = pos.below(); below.getY() >= Math.max(level.getMinBuildHeight(), pos.getY() - STONE_SEARCH); below = below.below()) {
            BlockState state = level.getBlockState(below);
            if (state.getBlock().asItem().getDefaultInstance().is(ModTags.CAIRN_STONES)) {
                return BuiltInRegistries.BLOCK.getKey(state.getBlock());
            }
        }
        return SmallStoneItem.DEFAULT_SOURCE;
    }
}
