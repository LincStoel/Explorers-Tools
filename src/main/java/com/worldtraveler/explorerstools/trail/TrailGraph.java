package com.worldtraveler.explorerstools.trail;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The cairns of one trail, each known by its bottom block, and the links between them. Links are made when a cairn joins
 * and then stay as they are, so adding a cairn never breaks the trail somewhere else.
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
     * already: the trail gets there anyway, and a line of cairns stays a line. Returns how many links were made.
     */
    public int join(BlockPos cairn, int range) {
        List<BlockPos> near = links.keySet().stream().filter(other -> !other.equals(cairn) && inRange(cairn, other, range))
                .sorted(Comparator.comparingDouble(cairn::distSqr)).limit(AUTO_LINKS).toList();
        links.putIfAbsent(cairn, new LinkedHashSet<>());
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

    public boolean linked(BlockPos a, BlockPos b) {
        return links.getOrDefault(a, Set.of()).contains(b);
    }

    /** Links two cairns of this trail, or unlinks them if they were linked. Returns whether they are linked now. */
    public boolean toggle(BlockPos a, BlockPos b) {
        if (linked(a, b)) {
            links.get(a).remove(b);
            links.get(b).remove(a);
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

    public boolean remove(BlockPos cairn) {
        Set<BlockPos> others = links.remove(cairn);
        if (others == null) {
            return false;
        }
        others.forEach(other -> links.get(other).remove(cairn));
        return true;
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
