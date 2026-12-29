package com.worldtraveler.explorerstools.testkit.glider;

import com.evandev.zipline.Cable;
import com.evandev.zipline.Cables;
import com.evandev.zipline.StraightCable;
import net.minecraft.world.phys.Vec3;

/** One straight cable for Ziplines Rezipped to find, in place of a chain from another mod. */
public final class TestCable {

    private static Cable cable;
    private static boolean registered;

    private TestCable() {
    }

    public static synchronized void set(String ends) {
        double[] n = java.util.Arrays.stream(ends.trim().split("\\s+")).mapToDouble(Double::parseDouble).toArray();
        cable = new StraightCable(new Vec3(n[0], n[1], n[2]), new Vec3(n[3], n[4], n[5]));
        if (!registered) {
            registered = true;
            Cables.registerProvider((level, pos, distance) -> cable);
        }
    }
}
