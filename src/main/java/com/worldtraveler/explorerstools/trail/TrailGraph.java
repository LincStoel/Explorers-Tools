package com.worldtraveler.explorerstools.trail;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The cairns of one trail, each known by its bottom block, and the links between them. Links are made when a cairn joins
 * and then stay as they are, so adding a cairn never breaks the trail somewhere else. Taking one away joins up the cairns
 * it was linked to, so that doesn't break the trail either.
 */
public final class TrailGraph {

    /** How many of the nearest cairns a new one links to. */
    private static final int AUTO_LINKS = 2;

    public record Link(BlockPos from, BlockPos to) {
    }

    private record Node(BlockPos pos, List<BlockPos> links) {
        static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Node::pos),
                BlockPos.CODEC.listOf().fieldOf("links").forGetter(Node::links)).apply(instance, Node::new));
    }

    public static final Codec<TrailGraph> CODEC = Node.CODEC.listOf().xmap(TrailGraph::new, TrailGraph::nodes);

    private final Map<BlockPos, Set<BlockPos>> links = new LinkedHashMap<>();

    public TrailGraph() {
    }

    private TrailGraph(List<Node> nodes) {
        nodes.forEach(node -> links.put(node.pos, new LinkedHashSet<>()));
        // Both ways, and only between cairns that exist, whatever the file says.
        nodes.forEach(node -> node.links.stream().filter(links::containsKey).forEach(other -> connect(node.pos, other)));
    }

    private List<Node> nodes() {
        return links.entrySet().stream().map(entry -> new Node(entry.getKey(), List.copyOf(entry.getValue()))).toList();
    }

    public boolean contains(BlockPos cairn) {
        return links.containsKey(cairn);
    }

    public boolean isEmpty() {
        return links.isEmpty();
    }

    public int size() {
        return links.size();
    }

    public static boolean inRange(BlockPos a, BlockPos b, int range) {
        return a.distSqr(b) <= (double) range * range;
    }

    /**
     * Adds a cairn, linked to the nearest two within {@code range}. The second is left out if it is linked to the first
     * already: the trail gets there anyway, and a line of cairns stays a line. But a cairn standing between those two goes
     * into their link, so one that is taken down and built again gets its old place back. Returns how many links were made.
     */
    public int join(BlockPos cairn, int range) {
        List<BlockPos> near = links.keySet().stream().filter(other -> !other.equals(cairn) && inRange(cairn, other, range))
                .sorted(Comparator.comparingDouble(cairn::distSqr)).limit(AUTO_LINKS).toList();
        links.putIfAbsent(cairn, new LinkedHashSet<>());
        if (near.size() == AUTO_LINKS && linked(near.getFirst(), near.getLast()) && isBetween(cairn, near.getFirst(), near.getLast())) {
            disconnect(near.getFirst(), near.getLast());
        }
        int made = 0;
        for (BlockPos other : near) {
            if (other == near.getFirst() || !linked(near.getFirst(), other)) {
                connect(cairn, other);
                made++;
            }
        }
        return made;
    }

    /** Adds a cairn with no links of its own. */
    public void joinAlone(BlockPos cairn) {
        links.putIfAbsent(cairn, new LinkedHashSet<>());
    }

    /** Links two cairns of this trail, however far apart. */
    public void link(BlockPos a, BlockPos b) {
        connect(a, b);
    }

    /** The cairn nearest to {@code pos}, whatever their heights, that isn't {@code except}. Null if there is none within {@code range}. */
    @Nullable
    public BlockPos nearest(BlockPos pos, int range, @Nullable BlockPos except) {
        return links.keySet().stream().filter(cairn -> !cairn.equals(except) && inRange(cairn.atY(0), pos.atY(0), range))
                .min(Comparator.comparingDouble(cairn -> cairn.atY(0).distSqr(pos.atY(0)))).orElse(null);
    }

    public boolean linked(BlockPos a, BlockPos b) {
        return links.getOrDefault(a, Set.of()).contains(b);
    }

    /** Links two cairns of this trail, or unlinks them if they were linked. Returns whether they are linked now. */
    public boolean toggle(BlockPos a, BlockPos b) {
        if (linked(a, b)) {
            disconnect(a, b);
            return false;
        }
        connect(a, b);
        return true;
    }

    private void connect(BlockPos a, BlockPos b) {
        if (!a.equals(b)) {
            links.get(a).add(b);
            links.get(b).add(a);
        }
    }

    private void disconnect(BlockPos a, BlockPos b) {
        links.get(a).remove(b);
        links.get(b).remove(a);
    }

    /** Whether going from {@code a} to {@code b} by way of {@code cairn} never turns back: the angle there is 90 degrees or more. */
    private static boolean isBetween(BlockPos cairn, BlockPos a, BlockPos b) {
        return cairn.distSqr(a) + cairn.distSqr(b) <= a.distSqr(b);
    }

    /**
     * Takes a cairn off the trail. The ones it was linked to are linked to each other where the trail would otherwise come
     * apart, by the shortest links that do it, however long those are.
     */
    public boolean remove(BlockPos cairn) {
        Set<BlockPos> others = links.remove(cairn);
        if (others == null) {
            return false;
        }
        others.forEach(other -> links.get(other).remove(cairn));
        heal(List.copyOf(others));
        return true;
    }

    private void heal(List<BlockPos> ends) {
        List<Link> gaps = new ArrayList<>();
        for (int i = 0; i < ends.size(); i++) {
            for (int j = i + 1; j < ends.size(); j++) {
                gaps.add(new Link(ends.get(i), ends.get(j)));
            }
        }
        gaps.sort(Comparator.comparingDouble(gap -> gap.from.distSqr(gap.to)));
        for (Link gap : gaps) {
            if (!reaches(gap.from, gap.to)) {
                connect(gap.from, gap.to);
            }
        }
    }

    /** Whether the trail leads from one cairn to the other, by any number of links. */
    private boolean reaches(BlockPos from, BlockPos to) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        Deque<BlockPos> next = new ArrayDeque<>(seen);
        while (!next.isEmpty()) {
            BlockPos at = next.remove();
            if (at.equals(to)) {
                return true;
            }
            links.get(at).stream().filter(seen::add).forEach(next::add);
        }
        return false;
    }

    /** Each link once. */
    public List<Link> links() {
        List<Link> all = new ArrayList<>();
        links.forEach((from, others) -> others.forEach(to -> {
            if (from.compareTo(to) < 0) {
                all.add(new Link(from, to));
            }
        }));
        return all;
    }
}
