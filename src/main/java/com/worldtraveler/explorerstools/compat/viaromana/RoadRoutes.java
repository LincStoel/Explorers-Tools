package com.worldtraveler.explorerstools.compat.viaromana;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.rasanovum.viaromana.path.Node;
import net.rasanovum.viaromana.path.PathGraph;
import net.rasanovum.viaromana.path.PathNetwork;

import java.util.ArrayList;
import java.util.List;

/** Finds the charted road between two cairns, in the copy of the road network that Via Romana keeps on the client. */
public final class RoadRoutes {

    /** How far from the road a cairn can stand and still be on it. */
    private static final double ROADSIDE = 10;
    /** A road longer than this many times the straight way isn't the way between these cairns. */
    private static final double MAX_DETOUR = 2;
    /** Cairns close together are allowed this much anyway: a small bend is a big detour there. */
    private static final double SHORT_DETOUR = 16;

    private RoadRoutes() {
    }

    /** Changes whenever the roads do. -1 while this level's haven't arrived. */
    public static long revision(Level level) {
        return PathNetwork.TYPE.ready() && level.dimension() == PathNetwork.TYPE.clientDimension() ? PathNetwork.TYPE.revision() : -1;
    }

    /** The points from one cairn to the other by road, both cairns included. Just the cairns if no road leads there. */
    public static List<BlockPos> between(Level level, BlockPos from, BlockPos to) {
        List<BlockPos> straight = List.of(from, to);
        if (revision(level) < 0) {
            return straight;
        }
        PathGraph roads = PathNetwork.TYPE.client();
        Node start = roads.nearest(from.asLong(), ROADSIDE).orElse(null);
        Node end = roads.nearest(to.asLong(), ROADSIDE).orElse(null);
        if (start == null || end == null || start == end) {
            return straight;
        }
        List<BlockPos> route = new ArrayList<>(roads.findPath(start.getPos(), end.getPos()).stream().map(Node::getBlockPos).toList());
        if (route.isEmpty()) {
            return straight;
        }
        // The nearest point of the road can be a step the wrong way.
        if (route.size() > 2 && turnsBack(from, route.get(0), route.get(1))) {
            route.removeFirst();
        }
        if (route.size() > 2 && turnsBack(to, route.getLast(), route.get(route.size() - 2))) {
            route.removeLast();
        }
        route.addFirst(from);
        route.addLast(to);
        double direct = Math.sqrt(from.distSqr(to));
        return length(route) <= Math.max(direct * MAX_DETOUR, direct + SHORT_DETOUR) ? route : straight;
    }

    private static boolean turnsBack(BlockPos cairn, BlockPos first, BlockPos second) {
        double dx = first.getX() - cairn.getX();
        double dz = first.getZ() - cairn.getZ();
        return dx * (second.getX() - first.getX()) + dz * (second.getZ() - first.getZ()) < 0;
    }

    private static double length(List<BlockPos> route) {
        double length = 0;
        for (int i = 1; i < route.size(); i++) {
            length += Math.sqrt(route.get(i - 1).distSqr(route.get(i)));
        }
        return length;
    }
}
