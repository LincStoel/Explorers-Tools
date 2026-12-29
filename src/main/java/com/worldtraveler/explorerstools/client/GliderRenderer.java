package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.Glide;
import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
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
    /** The strut under each wing. It ends where the wing bends, and hangs just clear of the canvas so as not to show above it. */
    private static final float STRUT_SPAN = INNER_SPAN - 0.5F;
    private static final float STRUT_DEPTH = 0.6F;
    private static final float STRUT_LENGTH = CHORD - 2;
    /** Where a brace ends inside the strut: low enough that its corners stay under the canvas, and this far from the leading edge. */
    private static final float BRACE_DEPTH = 0.8F;
    private static final float BRACE_CHORD = 10;
    /** How far the outer pole reaches into the inner one, to close the gap where they bend. */
    private static final float POLE_OVERLAP = 0.3F;
    /** Folded against the keel, where opening starts from. */
    private static final float FOLDED_SWEEP = 85;
    private static final float OPENING_TICKS = 5;

    /** The bar in first person, in pixels from the eyes: y points up and z to the back. */
    private static final float VIEW_BAR_Y = 6.5F;
    private static final float VIEW_BAR_Z = -16;
    private static final float VIEW_BAR_REACH = 13;
    private static final float VIEW_GRIP = 10.5F;
    /** How far below that the hands come up from as the glider opens. */
    private static final float VIEW_RAISE = 12;

    // Where things are on the texture. Poles are strips, one above the other.
    private static final int WAX_V = 24;
    /** The inner panel's is at the top, the outer panel's under it. */
    private static final int FIRE_U = 34;
    private static final int OUTER_U = INNER_SPAN;
    private static final int BAMBOO_V = 48;
    private static final int COPPER_V = 50;
    private static final int BLAZE_V = 52;
    private static final int CAP_V = 54;
    private static final int STRIP_LENGTH = 40;

    /** The banner's cloth on its own 64 by 64 texture. */
    private static final int BANNER_WIDTH = 20;
    private static final int BANNER_HEIGHT = 40;

    private GliderRenderer() {
    }

    static void render(PoseStack pose, MultiBufferSource buffers, int light, Glide glide, Player player, float partialTick, boolean withBar) {
        ItemStack glider = glide.glider();
        float opened = opened(glide, player, partialTick);
        float flex = Mth.sin((player.tickCount + partialTick) * 0.18F) * FLEX;
        RenderType type = RenderType.entityCutoutNoCull(TEXTURE);

        pose.pushPose();
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        VertexConsumer buffer = buffers.getBuffer(type);
        frame(pose, buffer, light, glider, withBar, opened, flex);
        for (int side = -1; side <= 1; side += 2) {
            wing(pose, side, opened, flex, buffers, type, light, glider);
        }
        pose.popPose();
    }

    private static float opened(Glide glide, Player player, float partialTick) {
        float opened = Mth.clamp((player.level().getGameTime() - glide.since() + partialTick) / OPENING_TICKS, 0, 1);
        return 1 - (1 - opened) * (1 - opened);
    }

    /** First person: the player's arms, reaching up to the bar. Fixed in the view, as a held item is. */
    static void renderHands(PoseStack pose, MultiBufferSource buffers, int light, Glide glide, AbstractClientPlayer player, float partialTick) {
        float sway = Mth.sin((player.tickCount + partialTick) * 0.12F) * 0.15F;
        pose.pushPose();
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        pose.translate(0, VIEW_BAR_Y + sway - VIEW_RAISE * (1 - opened(glide, player, partialTick)), VIEW_BAR_Z);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Vector3f top = new Vector3f(0, 11, 2);
        Vector3f left = new Vector3f(-VIEW_BAR_REACH, 0, 0);
        Vector3f right = new Vector3f(VIEW_BAR_REACH, 0, 0);
        beam(pose, buffer, left, right, 1, BAMBOO_V, light);
        beam(pose, buffer, left, top, 1, BAMBOO_V, light);
        beam(pose, buffer, right, top, 1, BAMBOO_V, light);
        if (!player.isInvisible()
                && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            arm(pose, buffers, light, player, renderer, 1);
            arm(pose, buffers, light, player, renderer, -1);
        }
        pose.popPose();
    }

    /** {@code side} is 1 for the right arm and -1 for the left. */
    private static void arm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, PlayerRenderer renderer, int side) {
        pose.pushPose();
        pose.translate(side * VIEW_GRIP, 0, 0);
        // From the shoulder to the hand, at a slant that keeps the shoulder out of view. The model's arm points along its y, and its x is the other way.
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(-side * 3, 6, -8)));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        // The middle of the fist to the bar, then the shoulder, where the model has its pivot, to where that leaves it.
        pose.translate(side, -8.5F, 0);
        pose.mulPose(Axis.ZP.rotation(-side * Gliders.ARM_LEAN));
        pose.translate(side * 5, -2, 0);
        pose.scale(16, 16, 16);
        if (side > 0) {
            renderer.renderRightHand(pose, buffers, light, player);
        } else {
            renderer.renderLeftHand(pose, buffers, light, player);
        }
        pose.popPose();
    }

    private static void frame(PoseStack pose, VertexConsumer buffer, int light, ItemStack glider, boolean withBar, float opened, float flex) {
        boolean fireproof = GliderUpgrade.FIREPROOF.isOn(glider);
        Vector3f nose = new Vector3f(0, KEEL_Y, NOSE_Z);
        Vector3f tail = new Vector3f(0, KEEL_Y, NOSE_Z + KEEL_LENGTH);
        beam(pose, buffer, nose, tail, 2, fireproof ? BLAZE_V : BAMBOO_V, fireproof ? LightTexture.FULL_BRIGHT : light, fireproof);
        if (GliderUpgrade.COPPER_LINED.isOn(glider)) {
            // A cap on the nose, where the leading edges meet.
            beam(pose, buffer, new Vector3f(0, KEEL_Y, NOSE_Z - 2), new Vector3f(0, KEEL_Y, NOSE_Z + 1), 3, CAP_V, light);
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
        // Braces from the bar's ends up to the strut of each wing, moving with it as the wing opens and flexes.
        Vector3f joint = wingTurn(opened, flex).transform(new Vector3f(STRUT_SPAN, BRACE_DEPTH, BRACE_CHORD)).add(0, KEEL_Y, NOSE_Z);
        beam(pose, buffer, left, joint, 1, BAMBOO_V, light);
        beam(pose, buffer, right, new Vector3f(-joint.x, joint.y, joint.z), 1, BAMBOO_V, light);
    }

    /** How the wing toward positive x is turned about the nose: unfolding from along the keel, and rising. */
    private static Quaternionf wingTurn(float opened, float flex) {
        return Axis.ZP.rotationDegrees(-(RISE + flex) * opened)
                .mul(Axis.YP.rotationDegrees(-Mth.lerp(opened, FOLDED_SWEEP, SWEEP)));
    }

    /** {@code side} is 1 for the wing toward positive x, which is the player's left. The other is its mirror image. */
    private static void wing(PoseStack pose, int side, float opened, float flex, MultiBufferSource buffers, RenderType type, int light, ItemStack glider) {
        pose.pushPose();
        pose.translate(0, KEEL_Y, NOSE_Z);
        pose.scale(side, 1, 1);
        pose.mulPose(wingTurn(opened, flex));

        int color = GliderItem.color(glider);
        DyeColor banner = glider.get(DataComponents.BASE_COLOR);
        boolean copper = GliderUpgrade.COPPER_LINED.isOn(glider);
        boolean waxed = GliderUpgrade.WAXED.isOn(glider);
        boolean fireproof = GliderUpgrade.FIREPROOF.isOn(glider);
        int pole = copper ? COPPER_V : BAMBOO_V;

        VertexConsumer buffer = buffers.getBuffer(type);
        panel(pose, buffer, INNER_SPAN, 0, 0, color, light);
        beam(pose, buffer, new Vector3f(0, 0, 0), new Vector3f(INNER_SPAN, 0, 0), 2, pole, light);
        beam(pose, buffer, new Vector3f(STRUT_SPAN, STRUT_DEPTH, 0), new Vector3f(STRUT_SPAN, STRUT_DEPTH, STRUT_LENGTH), 1, BAMBOO_V, light);
        if (waxed) {
            panel(pose, buffer, INNER_SPAN, 0, WAX_V, -1, light);
        }
        if (fireproof) {
            panel(pose, buffer, INNER_SPAN, FIRE_U, 0, -1, LightTexture.FULL_BRIGHT);
        }

        pose.translate(INNER_SPAN, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees((DROOP - flex) * opened));
        beam(pose, buffer, new Vector3f(-POLE_OVERLAP, 0, 0), new Vector3f(OUTER_SPAN, 0, 0), 2, pole, light);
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
        // Not Material.buffer: it keeps the first render type it is ever given, and vanilla's own banners give this one a type
        // that culls, which loses the back of the cloth on one wing and lets water show through.
        VertexConsumer buffer = material.sprite().wrap(buffers.getBuffer(type.apply(material.atlasLocation())));
        // Seen from above and behind, positive x is to the left.
        quad(pose.last(), buffer, OUTER_SPAN, side > 0 ? right : left, side > 0 ? left : right,
                1 / TEXTURE_SIZE, (1 + BANNER_HEIGHT) / TEXTURE_SIZE, color, light);
    }

    /** Lies flat, from the leading edge back. Seen from both sides. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float span, float u0, float u1, float v0, float v1, int color, int light) {
        vertex(pose, buffer, 0, 0, 0, u0, v0, 0, -1, 0, color, light);
        vertex(pose, buffer, 0, 0, CHORD, u0, v1, 0, -1, 0, color, light);
        vertex(pose, buffer, span, 0, CHORD, u1, v1, 0, -1, 0, color, light);
        vertex(pose, buffer, span, 0, 0, u1, v0, 0, -1, 0, color, light);
    }

    private static void beam(PoseStack pose, VertexConsumer buffer, Vector3f from, Vector3f to, float thickness, int v, int light) {
        beam(pose, buffer, from, to, thickness, v, light, false);
    }

    /**
     * A square pole between two points, as many pixels of the strip at {@code v} to each face as it is thick. One that
     * {@code glows} is lit as if every face looked up, or its underside would be dark however bright the light.
     */
    private static void beam(PoseStack pose, VertexConsumer buffer, Vector3f from, Vector3f to, float thickness, int v, int light, boolean glows) {
        Vector3f along = to.sub(from, new Vector3f());
        float length = along.length();
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        Quaternionf turn = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), along);
        pose.mulPose(turn);
        Vector3f up = turn.transformInverse(new Vector3f(0, -1, 0));
        float r = thickness / 2;
        float u1 = Math.min(length, STRIP_LENGTH) / TEXTURE_SIZE;
        float vTop = v / TEXTURE_SIZE;
        float vBottom = (v + thickness) / TEXTURE_SIZE;
        PoseStack.Pose last = pose.last();
        float[][] corners = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];
            float nx = glows ? up.x : (a[0] + b[0]) / (2 * r);
            float ny = glows ? up.y : (a[1] + b[1]) / (2 * r);
            float nz = glows ? up.z : 0;
            vertex(last, buffer, a[0], a[1], 0, 0, vTop, nx, ny, nz, -1, light);
            vertex(last, buffer, a[0], a[1], length, u1, vTop, nx, ny, nz, -1, light);
            vertex(last, buffer, b[0], b[1], length, u1, vBottom, nx, ny, nz, -1, light);
            vertex(last, buffer, b[0], b[1], 0, 0, vBottom, nx, ny, nz, -1, light);
        }
        for (int end = 0; end < 2; end++) {
            float z = end * length;
            float u = thickness / TEXTURE_SIZE;
            float nx = glows ? up.x : 0;
            float ny = glows ? up.y : 0;
            float nz = glows ? up.z : end * 2 - 1;
            vertex(last, buffer, -r, -r, z, 0, vTop, nx, ny, nz, -1, light);
            vertex(last, buffer, r, -r, z, u, vTop, nx, ny, nz, -1, light);
            vertex(last, buffer, r, r, z, u, vBottom, nx, ny, nz, -1, light);
            vertex(last, buffer, -r, r, z, 0, vBottom, nx, ny, nz, -1, light);
        }
        pose.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int color, int light) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
