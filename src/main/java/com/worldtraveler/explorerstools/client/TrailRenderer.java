package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.compat.viaromana.RoadRoutes;
import com.worldtraveler.explorerstools.compat.viaromana.ViaRomanaCompat;
import com.worldtraveler.explorerstools.trail.TrailCompass;
import com.worldtraveler.explorerstools.trail.TrailGraph;
import com.worldtraveler.explorerstools.trail.TrailPayload;
import com.worldtraveler.explorerstools.trail.TrailProfile;
import com.worldtraveler.explorerstools.trail.TrailRoute;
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
 * is depth-tested, so hills hide it, and it runs under trees rather than over them. With Via Romana, it takes the charted
 * road between two cairns where there is one.
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class TrailRenderer {

    private static final ResourceLocation SMOKE = ExplorersTools.id("textures/misc/trail_smoke.png");
    private static final float FADE_PER_TICK = 0.05F;
    /** Terrain changes and chunks load, so each path is laid again this often. */
    private static final int REBUILD_TICKS = 40;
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
        TrailRoute route;
        boolean byRoad;
        /** The state of the roads that the route was found in. */
        long roads = -1;
        float[] heights;
        int builtAt;

        Path(TrailGraph.Link link) {
            this.link = link;
            route = TrailRoute.through(List.of(link.from(), link.to()));
        }

        void findRoute(ClientLevel level) {
            long now = ViaRomanaCompat.LOADED ? RoadRoutes.revision(level) : -1;
            if (now != roads) {
                roads = now;
                List<BlockPos> points = RoadRoutes.between(level, link.from(), link.to());
                byRoad = points.size() > 2;
                route = TrailRoute.through(points);
            }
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

    /** For the test harness: each link that goes by road, as the middle of its smoke. */
    public static List<String> describeRoads() {
        return paths.stream().filter(path -> path.byRoad && path.heights != null).map(path -> {
            int middle = path.route.samples() / 2;
            return "%.1f %.1f %.1f".formatted(path.route.x[middle], path.heights[middle], path.route.z[middle]);
        }).toList();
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
                    path.findRoute(level);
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
        TrailRoute route = path.route;
        // A road says how high it runs, and may go through a hill.
        boolean surface = !path.byRoad && isOnSurface(level, path.link.from()) && isOnSurface(level, path.link.to());
        float[] ground = new float[route.samples()];
        for (int i = 0; i < ground.length; i++) {
            int x = Mth.floor(route.x[i]);
            int z = Mth.floor(route.z[i]);
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                ground[i] = Float.NaN;
            } else if (surface) {
                ground[i] = surfaceY(level, x, z);
            } else {
                ground[i] = floorY(level, x, z, (float) route.y[i]);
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
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = SmokeType.of(SMOKE);
        VertexConsumer smoke = buffers.getBuffer(type);
        for (Path path : paths) {
            if (path.heights != null) {
                draw(path, smoke, pose.last(), camera, time, 0.55F, HOVER, 0.95F * shownFade, 0.012F);
                draw(path, smoke, pose.last(), camera, time, 0.85F, HOVER + 0.22F, 0.6F * shownFade, -0.007F);
            }
        }
        buffers.endBatch(type);
    }

    private static void draw(Path path, VertexConsumer smoke, PoseStack.Pose pose, Vec3 camera, float time, float halfWidth,
                             float hover, float strength, float drift) {
        TrailRoute route = path.route;
        for (int i = 0; i < route.samples() - 1; i++) {
            float y1 = path.heights[i];
            float y2 = path.heights[i + 1];
            if (Float.isNaN(y1) || Float.isNaN(y2)) {
                continue;
            }
            float alpha1 = strength * nearness(route, i, camera);
            float alpha2 = strength * nearness(route, i + 1, camera);
            if (alpha1 <= 0 && alpha2 <= 0) {
                continue;
            }
            float sideX1 = sideX(route, i);
            float sideZ1 = sideZ(route, i);
            float sideX2 = sideX(route, i + 1);
            float sideZ2 = sideZ(route, i + 1);
            float sway1 = sway(i, time);
            float sway2 = sway(i + 1, time);
            float u1 = i * 0.125F + time * drift;
            float u2 = (i + 1) * 0.125F + time * drift;
            float left1 = sway1 - halfWidth;
            float left2 = sway2 - halfWidth;
            float right1 = sway1 + halfWidth;
            float right2 = sway2 + halfWidth;
            // From the camera, and only then as floats: those are too coarse for positions far out in the world.
            float x1 = (float) (route.x[i] - camera.x);
            float x2 = (float) (route.x[i + 1] - camera.x);
            float z1 = (float) (route.z[i] - camera.z);
            float z2 = (float) (route.z[i + 1] - camera.z);
            float top1 = (float) (y1 + hover - camera.y);
            float top2 = (float) (y2 + hover - camera.y);
            // The texture fades to its edges. Shader packs may give a whole quad the colour of one corner, so that can't.
            float[][] corners = {
                    {x1 + sideX1 * left1, top1, z1 + sideZ1 * left1, u1, 0, alpha1},
                    {x1 + sideX1 * right1, top1, z1 + sideZ1 * right1, u1, 1, alpha1},
                    {x2 + sideX2 * right2, top2, z2 + sideZ2 * right2, u2, 1, alpha2},
                    {x2 + sideX2 * left2, top2, z2 + sideZ2 * left2, u2, 0, alpha2}};
            // Both windings: the render type culls back faces, and the path can be seen from below.
            for (int c = 0; c < 4; c++) {
                vertex(smoke, pose, corners[c]);
            }
            for (int c = 3; c >= 0; c--) {
                vertex(smoke, pose, corners[c]);
            }
        }
    }

    private static void vertex(VertexConsumer smoke, PoseStack.Pose pose, float[] corner) {
        smoke.addVertex(pose, corner[0], corner[1], corner[2]).setColor(RED, GREEN, BLUE, (int) (corner[5] * 255))
                .setUv(corner[3], corner[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }

    /** To the side of the way the route goes here, so that the ribbon keeps its width round a bend and its pieces meet. */
    private static float sideX(TrailRoute route, int i) {
        return (float) (-along(route.z, i) / span(route, i));
    }

    private static float sideZ(TrailRoute route, int i) {
        return (float) (along(route.x, i) / span(route, i));
    }

    private static double span(TrailRoute route, int i) {
        return Math.max(0.001, Math.hypot(along(route.x, i), along(route.z, i)));
    }

    private static double along(double[] line, int i) {
        return line[Math.min(line.length - 1, i + 1)] - line[Math.max(0, i - 1)];
    }

    private static float sway(int sample, float time) {
        return Mth.sin(sample * 0.22F + time * 0.035F) * 0.14F;
    }

    private static float nearness(TrailRoute route, int i, Vec3 camera) {
        double dx = route.x[i] - camera.x;
        double dz = route.z[i] - camera.z;
        float distance = (float) Math.sqrt(dx * dx + dz * dz);
        return Mth.clamp((DRAW_DISTANCE - distance) / (DRAW_DISTANCE - FULL_DISTANCE), 0, 1);
    }
}
