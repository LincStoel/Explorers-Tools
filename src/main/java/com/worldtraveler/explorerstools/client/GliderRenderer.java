package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.Glide;
import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Function;

/**
 * Draws an open glider: two swept wings of canvas on a bamboo frame, each in two panels so that the wing arches. The outer
 * panel is as tall for its width as a banner, and carries one. Lengths are in pixels, sixteen to a block, in the space of
 * the player's model: y points down, z to the back, and the feet are at 24.
 */
final class GliderRenderer {

    private static final ResourceLocation TEXTURE = ExplorersTools.id("textures/entity/glider.png");
    private static final float TEXTURE_SIZE = 64;

    private static final float KEEL_Y = -19;
    private static final float NOSE_Z = -16;
    private static final float KEEL_LENGTH = 27;
    /** From the leading edge of a wing to its trailing edge. */
    private static final int CHORD = 24;
    private static final int INNER_SPAN = 22;
    private static final int OUTER_SPAN = 12;

    /** Degrees: how far the wings sweep back, rise from the keel, and droop again at the outer panel. */
    private static final float SWEEP = 25;
    private static final float RISE = 12;
    private static final float DROOP = 16;
    private static final float FLEX = 1.2F;
    /** Folded against the keel, where opening starts from. */
    private static final float FOLDED_SWEEP = 85;
    private static final float OPENING_TICKS = 5;

    // Where things are on the texture. Poles are strips, one above the other.
    private static final int WAX_V = 24;
    /** The inner panel's is at the top, the outer panel's under it. */
    private static final int FIRE_U = 34;
    private static final int OUTER_U = INNER_SPAN;
    private static final int BAMBOO_V = 48;
    private static final int COPPER_V = 50;
    private static final int BLAZE_V = 52;
    private static final int STRIP_LENGTH = 40;

    /** The banner's cloth on its own 64 by 64 texture. */
    private static final int BANNER_WIDTH = 20;
    private static final int BANNER_HEIGHT = 40;

    private GliderRenderer() {
    }

    static void render(PoseStack pose, MultiBufferSource buffers, int light, Glide glide, Player player, float partialTick, boolean withBar) {
        ItemStack glider = glide.glider();
        float opened = Mth.clamp((player.level().getGameTime() - glide.since() + partialTick) / OPENING_TICKS, 0, 1);
        opened = 1 - (1 - opened) * (1 - opened);
        float flex = Mth.sin((player.tickCount + partialTick) * 0.18F) * FLEX;
        RenderType type = RenderType.entityCutoutNoCull(TEXTURE);

        pose.pushPose();
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        VertexConsumer buffer = buffers.getBuffer(type);
        frame(pose, buffer, light, glider, withBar, opened);
        for (int side = -1; side <= 1; side += 2) {
            wing(pose, side, opened, flex, buffers, type, light, glider);
        }
        pose.popPose();
    }

    private static void frame(PoseStack pose, VertexConsumer buffer, int light, ItemStack glider, boolean withBar, float opened) {
        boolean fireproof = GliderUpgrade.FIREPROOF.isOn(glider);
        Vector3f nose = new Vector3f(0, KEEL_Y, NOSE_Z);
        Vector3f tail = new Vector3f(0, KEEL_Y, NOSE_Z + KEEL_LENGTH);
        beam(pose, buffer, nose, tail, 2, fireproof ? BLAZE_V : BAMBOO_V, fireproof ? LightTexture.FULL_BRIGHT : light);
        if (GliderUpgrade.COPPER_LINED.isOn(glider)) {
            // A cap on the nose, where the leading edges meet.
            beam(pose, buffer, new Vector3f(0, KEEL_Y, NOSE_Z - 2), new Vector3f(0, KEEL_Y, NOSE_Z + 1), 3, COPPER_V, light);
        }
        if (!withBar) {
            return;
        }
        Vector3f top = new Vector3f(0, KEEL_Y + 1, -3);
        Vector3f left = new Vector3f(9, -7, -5);
        Vector3f right = new Vector3f(-9, -7, -5);
        beam(pose, buffer, left, right, 1, BAMBOO_V, light);
        beam(pose, buffer, top, left, 1, BAMBOO_V, light);
        beam(pose, buffer, top, right, 1, BAMBOO_V, light);
        if (opened == 1) {
            // Braces from the bar's ends up to where each wing bends.
            double sweep = Math.toRadians(SWEEP);
            double rise = Math.toRadians(RISE);
            float out = (float) (INNER_SPAN * Math.cos(sweep) + -10 * Math.sin(sweep));
            float back = (float) (INNER_SPAN * Math.sin(sweep) + 10 * Math.cos(sweep));
            float y = KEEL_Y + 1 - (float) (out * Math.sin(rise));
            float x = (float) (out * Math.cos(rise));
            beam(pose, buffer, left, new Vector3f(x, y, NOSE_Z + back), 1, BAMBOO_V, light);
            beam(pose, buffer, right, new Vector3f(-x, y, NOSE_Z + back), 1, BAMBOO_V, light);
        }
    }

    /** {@code side} is 1 for the wing toward positive x, which is the player's left. The other is its mirror image. */
    private static void wing(PoseStack pose, int side, float opened, float flex, MultiBufferSource buffers, RenderType type, int light, ItemStack glider) {
        pose.pushPose();
        pose.translate(0, KEEL_Y, NOSE_Z);
        pose.scale(side, 1, 1);
        pose.mulPose(Axis.ZP.rotationDegrees(-(RISE + flex) * opened));
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(opened, FOLDED_SWEEP, SWEEP)));

        int color = GliderItem.color(glider);
        DyeColor banner = glider.get(DataComponents.BASE_COLOR);
        boolean copper = GliderUpgrade.COPPER_LINED.isOn(glider);
        boolean waxed = GliderUpgrade.WAXED.isOn(glider);
        boolean fireproof = GliderUpgrade.FIREPROOF.isOn(glider);
        int pole = copper ? COPPER_V : BAMBOO_V;

        VertexConsumer buffer = buffers.getBuffer(type);
        panel(pose, buffer, INNER_SPAN, 0, 0, color, light);
        beam(pose, buffer, new Vector3f(0, 0, 0), new Vector3f(INNER_SPAN, 0, 0), 2, pole, light);
        if (waxed) {
            panel(pose, buffer, INNER_SPAN, 0, WAX_V, -1, light);
        }
        if (fireproof) {
            panel(pose, buffer, INNER_SPAN, FIRE_U, 0, -1, LightTexture.FULL_BRIGHT);
        }

        pose.translate(INNER_SPAN, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((DROOP - flex) * opened));
        beam(pose, buffer, new Vector3f(0, 0, 0), new Vector3f(OUTER_SPAN, 0, 0), 2, pole, light);
        if (banner == null) {
            panel(pose, buffer, OUTER_SPAN, OUTER_U, 0, color, light);
            if (waxed) {
                panel(pose, buffer, OUTER_SPAN, OUTER_U, WAX_V, -1, light);
            }
            if (fireproof) {
                panel(pose, buffer, OUTER_SPAN, FIRE_U, WAX_V, -1, LightTexture.FULL_BRIGHT);
            }
        } else {
            // Nothing over a banner: the rest of the wing shows the upgrades.
            banner(pose, buffers, side, banner, glider.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY), light);
        }
        pose.popPose();
    }

    /** One panel of canvas, or of something on the canvas, with its texture at (u, v). */
    private static void panel(PoseStack pose, VertexConsumer buffer, int span, int u, int v, int color, int light) {
        quad(pose.last(), buffer, span, u / TEXTURE_SIZE, (u + span) / TEXTURE_SIZE, v / TEXTURE_SIZE, (v + CHORD) / TEXTURE_SIZE, color, light);
    }

    /** The banner, its top along the leading edge, reading the right way round from above on both wings. */
    private static void banner(PoseStack pose, MultiBufferSource buffers, int side, DyeColor base, BannerPatternLayers patterns, int light) {
        bannerLayer(pose, buffers, side, ModelBakery.BANNER_BASE, RenderType::entityCutoutNoCull, -1, light);
        bannerLayer(pose, buffers, side, Sheets.BANNER_BASE, RenderType::entityNoOutline, base.getTextureDiffuseColor(), light);
        for (int i = 0; i < patterns.layers().size() && i < 16; i++) {
            BannerPatternLayers.Layer layer = patterns.layers().get(i);
            bannerLayer(pose, buffers, side, Sheets.getBannerMaterial(layer.pattern()), RenderType::entityNoOutline,
                    layer.color().getTextureDiffuseColor(), light);
        }
    }

    private static void bannerLayer(PoseStack pose, MultiBufferSource buffers, int side, Material material,
                                    Function<ResourceLocation, RenderType> type, int color, int light) {
        float left = 1 / TEXTURE_SIZE;
        float right = (1 + BANNER_WIDTH) / TEXTURE_SIZE;
        // Seen from above and behind, positive x is to the left.
        quad(pose.last(), material.buffer(buffers, type), OUTER_SPAN, side > 0 ? right : left, side > 0 ? left : right,
                1 / TEXTURE_SIZE, (1 + BANNER_HEIGHT) / TEXTURE_SIZE, color, light);
    }

    /** Lies flat, from the leading edge back. Seen from both sides. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float span, float u0, float u1, float v0, float v1, int color, int light) {
        vertex(pose, buffer, 0, 0, 0, u0, v0, 0, -1, 0, color, light);
        vertex(pose, buffer, 0, 0, CHORD, u0, v1, 0, -1, 0, color, light);
        vertex(pose, buffer, span, 0, CHORD, u1, v1, 0, -1, 0, color, light);
        vertex(pose, buffer, span, 0, 0, u1, v0, 0, -1, 0, color, light);
    }

    /** A square pole between two points, two pixels of the strip at {@code v} to each face. */
    private static void beam(PoseStack pose, VertexConsumer buffer, Vector3f from, Vector3f to, float thickness, int v, int light) {
        Vector3f along = to.sub(from, new Vector3f());
        float length = along.length();
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), along));
        float r = thickness / 2;
        float u1 = Math.min(length, STRIP_LENGTH) / TEXTURE_SIZE;
        float vTop = v / TEXTURE_SIZE;
        float vBottom = (v + Math.min(thickness, 2)) / TEXTURE_SIZE;
        PoseStack.Pose last = pose.last();
        float[][] corners = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];
            float nx = (a[0] + b[0]) / (2 * r);
            float ny = (a[1] + b[1]) / (2 * r);
            vertex(last, buffer, a[0], a[1], 0, 0, vTop, nx, ny, 0, -1, light);
            vertex(last, buffer, a[0], a[1], length, u1, vTop, nx, ny, 0, -1, light);
            vertex(last, buffer, b[0], b[1], length, u1, vBottom, nx, ny, 0, -1, light);
            vertex(last, buffer, b[0], b[1], 0, 0, vBottom, nx, ny, 0, -1, light);
        }
        for (int end = 0; end < 2; end++) {
            float z = end * length;
            float u = 2 / TEXTURE_SIZE;
            vertex(last, buffer, -r, -r, z, 0, vTop, 0, 0, end * 2 - 1, -1, light);
            vertex(last, buffer, r, -r, z, u, vTop, 0, 0, end * 2 - 1, -1, light);
            vertex(last, buffer, r, r, z, u, vBottom, 0, 0, end * 2 - 1, -1, light);
            vertex(last, buffer, -r, r, z, 0, vBottom, 0, 0, end * 2 - 1, -1, light);
        }
        pose.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int color, int light) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
