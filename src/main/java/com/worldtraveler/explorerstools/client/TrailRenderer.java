package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.trail.TrailCompass;
import com.worldtraveler.explorerstools.trail.TrailGraph;
import com.worldtraveler.explorerstools.trail.TrailPayload;
import com.worldtraveler.explorerstools.trail.TrailProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the trail of the compass in the player's hand: a ribbon of smoke lying on the ground between linked cairns. It
 * is depth-tested, so hills hide it, and it runs under trees rather than over them.
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class TrailRenderer {

    private static final ResourceLocation SMOKE = ExplorersTools.id("textures/misc/trail_smoke.png");
    private static final float FADE_PER_TICK = 0.05F;
    /** Terrain changes and chunks load, so each path is laid again this often. */
    private static final int REBUILD_TICKS = 40;
    private static final int SAMPLES_PER_BLOCK = 2;
    private static final int SMOOTHING = 2;
    private static final float HOVER = 0.12F;
    private static final float FULL_DISTANCE = 64;
    private static final float DRAW_DISTANCE = 160;
    /** How far above or below the straight line to look for a floor, underground. */
    private static final int FLOOR_SEARCH = 24;
    private static final int RED = 214;
    private static final int GREEN = 230;
    private static final int BLUE = 240;

    /** One link laid over the terrain. A height is NaN where the ground isn't loaded. */
    private static final class Path {
        final TrailGraph.Link link;
        final int samples;
        float[] heights;
        int builtAt;

        Path(TrailGraph.Link link) {
            this.link = link;
            double dx = link.to().getX() - link.from().getX();
            double dz = link.to().getZ() - link.from().getZ();
            samples = Math.max(2, (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) * SAMPLES_PER_BLOCK) + 1);
        }

        double x(int i) {
            return Mth.lerp(i / (samples - 1.0), link.from().getX(), link.to().getX()) + 0.5;
        }

        double z(int i) {
            return Mth.lerp(i / (samples - 1.0), link.from().getZ(), link.to().getZ()) + 0.5;
        }
    }

    private static TrailPayload shown;
    private static List<Path> paths = List.of();
    private static float fade;
    private static float lastFade;
    private static int ticks;

    private TrailRenderer() {
    }

    /** What is on show, for the test harness: links laid, and how visible they are. */
    public static String describe() {
        long laid = paths.stream().filter(path -> path.heights != null).count();
        return laid + " " + fade;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TrailPayload.clear();
        shown = null;
        paths = List.of();
        fade = lastFade = 0;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        ticks++;
        lastFade = fade;
        TrailPayload latest = TrailPayload.latest();
        String held = TrailCompass.heldTrail(minecraft.player);
        boolean follow = latest != null && !held.isEmpty() && held.equals(latest.trail()) && latest.dimension() == level.dimension();
        // Another trail, or another dimension: the old one goes first.
        boolean same = shown != null && follow && shown.trail().equals(latest.trail()) && shown.dimension() == latest.dimension();
        fade = Mth.clamp(fade + (same ? FADE_PER_TICK : -FADE_PER_TICK), 0, 1);
        if (shown != null && shown.dimension() != level.dimension()) {
            fade = lastFade = 0;
        }
        if (follow && latest != shown && (same || fade == 0)) {
            show(latest);
        }
        if (fade > 0 || same) {
            for (int i = 0; i < paths.size(); i++) {
                Path path = paths.get(i);
                // Spread out, so that they aren't all laid on the same tick.
                if (path.heights == null || ticks - path.builtAt >= REBUILD_TICKS + i % 10) {
                    path.heights = lay(level, path);
                    path.builtAt = ticks;
                }
            }
        }
    }

    private static void show(TrailPayload trail) {
        List<Path> next = new ArrayList<>();
        for (TrailGraph.Link link : trail.links()) {
            next.add(paths.stream().filter(path -> path.link.equals(link)).findFirst().orElseGet(() -> new Path(link)));
        }
        paths = next;
        shown = trail;
    }

    // --- Laying the path

    private static float[] lay(ClientLevel level, Path path) {
        boolean surface = isOnSurface(level, path.link.from()) && isOnSurface(level, path.link.to());
        float[] ground = new float[path.samples];
        for (int i = 0; i < path.samples; i++) {
            int x = Mth.floor(path.x(i));
            int z = Mth.floor(path.z(i));
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                ground[i] = Float.NaN;
            } else if (surface) {
                ground[i] = surfaceY(level, x, z);
            } else {
                ground[i] = floorY(level, x, z, Mth.lerp(i / (path.samples - 1.0F), path.link.from().getY(), path.link.to().getY()));
            }
        }
        return TrailProfile.smooth(ground, SMOOTHING);
    }

    private static boolean isOnSurface(ClientLevel level, BlockPos cairn) {
        return !level.hasChunkAt(cairn) || surfaceY(level, cairn.getX(), cairn.getZ()) <= cairn.getY() + 1;
    }

    /** The top of the ground or water, passing over trees and the like ({@code #explorerstools:trail_ignores}). */
    private static float surfaceY(ClientLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        while (pos.getY() > level.getMinBuildHeight()) {
            float top = groundTop(level, pos);
            if (!Float.isNaN(top)) {
                return top;
            }
            pos.move(0, -1, 0);
        }
        return pos.getY();
    }

    /** The floor nearest to {@code near} with open space above it, or {@code near} itself over a drop. */
    private static float floorY(ClientLevel level, int x, int z, float near) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int start = Mth.floor(near) - 1;
        for (int offset = 0; offset <= FLOOR_SEARCH; offset++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                int y = start + sign * offset;
                float top = groundTop(level, pos.set(x, y, z));
                if (!Float.isNaN(top) && Float.isNaN(groundTop(level, pos.set(x, y + 1, z)))) {
                    return top;
                }
            }
        }
        return near;
    }

    /** The top of this block if it is ground, else NaN. */
    private static float groundTop(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(ModTags.TRAIL_IGNORES)) {
            return Float.NaN;
        }
        if (!state.getFluidState().isEmpty()) {
            return pos.getY() + state.getFluidState().getHeight(level, pos);
        }
        var shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() ? Float.NaN : pos.getY() + (float) shape.max(net.minecraft.core.Direction.Axis.Y);
    }

    // --- Drawing it

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || paths.isEmpty()) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float shownFade = Mth.lerp(partialTick, lastFade, fade);
        if (shownFade <= 0) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float time = ticks + partialTick;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.beaconBeam(SMOKE, true);
        VertexConsumer smoke = buffers.getBuffer(type);
        for (Path path : paths) {
            if (path.heights != null) {
                draw(path, smoke, pose.last(), camera, time, 0.55F, HOVER, 0.62F * shownFade, 0.012F);
                draw(path, smoke, pose.last(), camera, time, 0.85F, HOVER + 0.22F, 0.34F * shownFade, -0.007F);
            }
        }
        buffers.endBatch(type);
        pose.popPose();
    }

    private static void draw(Path path, VertexConsumer smoke, PoseStack.Pose pose, Vec3 camera, float time, float halfWidth,
                             float hover, float strength, float drift) {
        double dx = path.x(path.samples - 1) - path.x(0);
        double dz = path.z(path.samples - 1) - path.z(0);
        double length = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
        float sideX = (float) (-dz / length);
        float sideZ = (float) (dx / length);
        for (int i = 0; i < path.samples - 1; i++) {
            float y1 = path.heights[i];
            float y2 = path.heights[i + 1];
            if (Float.isNaN(y1) || Float.isNaN(y2)) {
                continue;
            }
            float alpha1 = strength * nearness(path, i, camera);
            float alpha2 = strength * nearness(path, i + 1, camera);
            if (alpha1 <= 0 && alpha2 <= 0) {
                continue;
            }
            float sway1 = sway(i, time);
            float sway2 = sway(i + 1, time);
            float u1 = i * 0.125F + time * drift;
            float u2 = (i + 1) * 0.125F + time * drift;
            // Two strips, fading from the middle out to each edge.
            for (int side = -1; side <= 1; side += 2) {
                float edge1 = sway1 + side * halfWidth;
                float edge2 = sway2 + side * halfWidth;
                float v = 0.5F + side * 0.5F;
                float[][] corners = {
                        {(float) path.x(i) + sideX * sway1, y1 + hover, (float) path.z(i) + sideZ * sway1, u1, 0.5F, alpha1},
                        {(float) path.x(i) + sideX * edge1, y1 + hover, (float) path.z(i) + sideZ * edge1, u1, v, 0},
                        {(float) path.x(i + 1) + sideX * edge2, y2 + hover, (float) path.z(i + 1) + sideZ * edge2, u2, v, 0},
                        {(float) path.x(i + 1) + sideX * sway2, y2 + hover, (float) path.z(i + 1) + sideZ * sway2, u2, 0.5F, alpha2}};
                // Both windings: the render type culls back faces, and the path can be seen from below.
                for (int c = 0; c < 4; c++) {
                    vertex(smoke, pose, corners[c]);
                }
                for (int c = 3; c >= 0; c--) {
                    vertex(smoke, pose, corners[c]);
                }
            }
        }
    }

    private static void vertex(VertexConsumer smoke, PoseStack.Pose pose, float[] corner) {
        smoke.addVertex(pose, corner[0], corner[1], corner[2]).setColor(RED, GREEN, BLUE, (int) (corner[5] * 255))
                .setUv(corner[3], corner[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    private static float sway(int sample, float time) {
        return Mth.sin(sample * 0.22F + time * 0.035F) * 0.14F;
    }

    private static float nearness(Path path, int i, Vec3 camera) {
        double dx = path.x(i) - camera.x;
        double dz = path.z(i) - camera.z;
        float distance = (float) Math.sqrt(dx * dx + dz * dz);
        return Mth.clamp((DRAW_DISTANCE - distance) / (DRAW_DISTANCE - FULL_DISTANCE), 0, 1);
    }
}
