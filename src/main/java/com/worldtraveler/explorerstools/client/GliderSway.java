package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector2f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A gliding player swings from the bar like a pendulum: trailing behind the way they fly, and swinging through as they stop. The
 * wing stays level. Only for show, in third person.
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class GliderSway {

    /** Degrees of swing for each block per tick of speed, and for each block per tick that the speed changes by in a tick. */
    private static final float DRAG = 40;
    private static final float INERTIA = 350;
    private static final float MOST = 18;
    /** The spring that takes the body there: how fast it swings, in radians per tick, and how soon it settles (1 never overshoots). */
    private static final float SWING_SPEED = 0.3F;
    private static final float DAMPING = 0.4F;
    /** How much further the legs swing than the body, as a share of its swing. */
    private static final float LEGS = 0.5F;

    /** The bar, in blocks, in the space of the player's model. */
    private static final float BAR_Y = -7 / 16F;
    private static final float BAR_Z = -5 / 16F;

    private static final Map<Player, Swing> SWINGS = new WeakHashMap<>();

    /** In degrees along the world's x and z, so that turning around doesn't swing the body with it. */
    private static final class Swing {
        private final Vector2f speed = new Vector2f();
        private final Vector2f angle = new Vector2f();
        private final Vector2f lastAngle = new Vector2f();
        private final Vector2f turning = new Vector2f();
        private boolean started;

        private void tick(Player player) {
            // How far it really went: other players have no speed of their own here.
            Vector2f now = new Vector2f((float) (player.getX() - player.xo), (float) (player.getZ() - player.zo));
            if (!started) {
                started = true;
                speed.set(now);
            }
            Vector2f target = new Vector2f(now).sub(speed).mul(INERTIA).add(now.x * DRAG, now.y * DRAG);
            speed.set(now);
            if (target.length() > MOST) {
                target.normalize(MOST);
            }
            lastAngle.set(angle);
            turning.add(target.sub(angle).mul(SWING_SPEED * SWING_SPEED)).mul(1 / (1 + 2 * DAMPING * SWING_SPEED));
            angle.add(turning);
        }
    }

    private GliderSway() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            SWINGS.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        for (Player player : minecraft.level.players()) {
            if (Gliders.isGliding(player)) {
                SWINGS.computeIfAbsent(player, key -> new Swing()).tick(player);
            } else {
                SWINGS.remove(player);
            }
        }
    }

    /** Radians about the model's x (the feet to the back) and z (the feet to the player's right). */
    private static Vector2f swing(Player player, float partialTick) {
        Swing swing = SWINGS.get(player);
        if (swing == null) {
            return new Vector2f();
        }
        Vector2f angle = new Vector2f(swing.lastAngle).lerp(swing.angle, partialTick).mul(Mth.DEG_TO_RAD);
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw);
        float cos = Mth.cos(yaw);
        return new Vector2f(angle.y * cos - angle.x * sin, angle.x * cos + angle.y * sin);
    }

    /** How much further back the legs hang, in radians. */
    public static float legs(Player player, float partialTick) {
        return swing(player, partialTick).x * LEGS;
    }

    /** Swings the model about the bar. */
    public static void apply(PoseStack pose, Player player, float partialTick) {
        turn(pose, rotation(player, partialTick));
    }

    /** Takes that off again, for the wing. */
    static void undo(PoseStack pose, Player player, float partialTick) {
        turn(pose, rotation(player, partialTick).invert());
    }

    private static Quaternionf rotation(Player player, float partialTick) {
        Vector2f swing = swing(player, partialTick);
        return new Quaternionf().rotationXYZ(swing.x, 0, swing.y);
    }

    private static void turn(PoseStack pose, Quaternionf rotation) {
        pose.rotateAround(rotation, 0, BAR_Y, BAR_Z);
    }
}
