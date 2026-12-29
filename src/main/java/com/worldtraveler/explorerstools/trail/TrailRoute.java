package com.worldtraveler.explorerstools.trail;

import net.minecraft.core.BlockPos;

import java.util.List;

/** The line a link's smoke follows, as points evenly spaced along it: straight, or through the points of a road. */
public final class TrailRoute {

    private static final int SAMPLES_PER_BLOCK = 2;
    /** Corners are rounded over this many samples to either side. */
    private static final int ROUNDING = 6;

    /** One entry for each sample. {@code y} is only a guide to where the ground should be. */
    public final double[] x;
    public final double[] y;
    public final double[] z;

    private TrailRoute(int samples) {
        x = new double[samples];
        y = new double[samples];
        z = new double[samples];
    }

    /** From the first of at least two points to the last. */
    public static TrailRoute through(List<BlockPos> points) {
        double[] along = new double[points.size()];
        for (int i = 1; i < along.length; i++) {
            double dx = points.get(i).getX() - points.get(i - 1).getX();
            double dz = points.get(i).getZ() - points.get(i - 1).getZ();
            along[i] = along[i - 1] + Math.sqrt(dx * dx + dz * dz);
        }
        double length = along[along.length - 1];
        TrailRoute route = new TrailRoute(Math.max(2, (int) Math.ceil(length * SAMPLES_PER_BLOCK) + 1));
        int at = 1;
        for (int i = 0; i < route.x.length; i++) {
            double distance = length * i / (route.x.length - 1);
            while (at < along.length - 1 && along[at] < distance) {
                at++;
            }
            BlockPos from = points.get(at - 1);
            BlockPos to = points.get(at);
            double gap = along[at] - along[at - 1];
            // Two cairns in one column are no distance apart.
            double t = gap > 0 ? Math.min(1, (distance - along[at - 1]) / gap) : (double) i / (route.x.length - 1);
            route.x[i] = from.getX() + t * (to.getX() - from.getX()) + 0.5;
            route.y[i] = from.getY() + t * (to.getY() - from.getY());
            route.z[i] = from.getZ() + t * (to.getZ() - from.getZ()) + 0.5;
        }
        round(route.x);
        round(route.z);
        return route;
    }

    /** The mean of as many samples before as after, so the ends stay put and a straight line stays as it is. */
    private static void round(double[] line) {
        double[] before = line.clone();
        for (int i = 0; i < line.length; i++) {
            int reach = Math.min(ROUNDING, Math.min(i, line.length - 1 - i));
            double sum = 0;
            for (int j = i - reach; j <= i + reach; j++) {
                sum += before[j];
            }
            line[i] = sum / (2 * reach + 1);
        }
    }

    public int samples() {
        return x.length;
    }
}
