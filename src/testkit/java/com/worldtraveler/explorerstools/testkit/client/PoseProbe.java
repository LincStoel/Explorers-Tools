package com.worldtraveler.explorerstools.testkit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.worldtraveler.explorerstools.testkit.TestkitMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.TreeMap;

/** How the player's whole model was turned and moved in each recent frame, by the time its layers (such as the glider) are drawn. */
@EventBusSubscriber(modid = TestkitMod.MOD_ID, value = Dist.CLIENT)
public final class PoseProbe {

    private static final int FRAMES = 400;
    private static final Deque<double[]> SAMPLES = new ArrayDeque<>();

    /** By part of the model: the lowest and highest x, y and z, three angles and three scales since the last call to {@link #drainParts}. */
    private static final Map<String, float[][]> PARTS = new TreeMap<>();

    private PoseProbe() {
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new Layer(renderer));
            }
        }
    }

    /**
     * The frames since the last call. For each: ticks, degrees the model leans to its side and forward, degrees it is turned from the
     * player's body yaw, blocks its feet are from the player's (three axes), the body yaw, the head's three
     * angles, how far its pitch and yaw are from where the player looks, and the pitch and yaw of that look in degrees.
     */
    static JsonArray drain() {
        JsonArray frames = new JsonArray();
        for (double[] sample : SAMPLES) {
            JsonArray frame = new JsonArray();
            for (double value : sample) {
                frame.add(Math.round(value * 1000) / 1000.0);
            }
            frames.add(frame);
        }
        SAMPLES.clear();
        return frames;
    }

    /** For each part, how it was placed: nine lowest values, then nine highest. A part inside another is named by its number there. */
    static JsonObject drainParts() {
        JsonObject parts = new JsonObject();
        PARTS.forEach((name, range) -> {
            JsonArray values = new JsonArray();
            for (float[] end : range) {
                for (float value : end) {
                    values.add(Math.round(value * 1000) / 1000.0);
                }
            }
            parts.add(name, values);
        });
        PARTS.clear();
        return parts;
    }

    private static void see(String name, ModelPart part) {
        int[] number = {0};
        // The part itself comes first.
        part.getAllParts().forEach(one -> {
            float[] now = {one.x, one.y, one.z, one.xRot, one.yRot, one.zRot, one.xScale, one.yScale, one.zScale};
            float[][] range = PARTS.computeIfAbsent(number[0] == 0 ? name : name + "/" + number[0], key -> new float[][]{now.clone(), now.clone()});
            number[0]++;
            for (int i = 0; i < now.length; i++) {
                range[0][i] = Math.min(range[0][i], now[i]);
                range[1][i] = Math.max(range[1][i], now[i]);
            }
        });
    }

    private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

        private Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                           float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            Minecraft mc = Minecraft.getInstance();
            if (player != mc.player || mc.screen != null) {
                return;
            }
            Matrix4f pose = stack.last().pose();
            // Model space has y down and the face toward -z.
            Vector3f up = pose.transformDirection(new Vector3f(0, -1, 0)).normalize();
            Vector3f ahead = pose.transformDirection(new Vector3f(0, 0, -1)).normalize();
            Vector3f feet = pose.transformPosition(new Vector3f(0, 1.501F, 0));
            Vec3 at = player.getPosition(partialTick).subtract(mc.gameRenderer.getMainCamera().getPosition());
            float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            double yaw = Math.toRadians(bodyYaw);
            double side = up.x * -Math.cos(yaw) + up.z * -Math.sin(yaw);
            double forward = up.x * -Math.sin(yaw) + up.z * Math.cos(yaw);
            double turned = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-ahead.x, ahead.z)) - bodyYaw);
            var model = getParentModel();
            var head = model.head;
            see("head", head);
            see("hat", model.hat);
            see("body", model.body);
            see("jacket", model.jacket);
            see("rightArm", model.rightArm);
            see("leftArm", model.leftArm);
            see("rightSleeve", model.rightSleeve);
            see("leftSleeve", model.leftSleeve);
            see("rightLeg", model.rightLeg);
            see("leftLeg", model.leftLeg);
            see("rightPants", model.rightPants);
            see("leftPants", model.leftPants);
            if (SAMPLES.size() >= FRAMES) {
                SAMPLES.removeFirst();
            }
            SAMPLES.add(new double[]{player.tickCount + partialTick, Math.toDegrees(Math.asin(Mth.clamp(side, -1, 1))),
                    Math.toDegrees(Math.asin(Mth.clamp(forward, -1, 1))), turned, feet.x - at.x, feet.y - at.y, feet.z - at.z,
                    bodyYaw, head.xRot, head.yRot, head.zRot,
                    head.xRot - Math.toRadians(player.getViewXRot(partialTick)),
                    Math.toRadians(Mth.wrapDegrees(Math.toDegrees(head.yRot) - Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot) + bodyYaw)),
                    player.getViewXRot(partialTick), player.getViewYRot(partialTick)});
        }
    }
}
