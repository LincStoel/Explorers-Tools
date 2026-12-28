package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.CairnBlockEntity;
import com.worldtraveler.explorerstools.cairn.CairnStone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Draws each stone of a cairn as a box, turned the way it was laid and tinted like the block it came from. */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public class CairnRenderer implements BlockEntityRenderer<CairnBlockEntity> {

    private static final ResourceLocation TEXTURE = ExplorersTools.id("block/cairn_stone");
    /** Cairns are for seeing from afar, so further than the usual 64. */
    private static final int VIEW_DISTANCE = 192;

    public CairnRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CairnBlockEntity cairn, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TEXTURE);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        for (int i = 0; i < cairn.stones().size(); i++) {
            CairnStone stone = cairn.stones().get(i);
            pose.pushPose();
            turn(pose, stone);
            box(buffer, pose.last(), sprite, stone.box(i), StoneTints.of(stone.source()), light, overlay);
            pose.popPose();
        }
    }

    private static void turn(PoseStack pose, CairnStone stone) {
        pose.rotateAround(Axis.YP.rotationDegrees(-stone.yaw()), 0.5F, 0, 0.5F);
    }

    /** Outlines the stones as they are drawn, in place of the stepped edges of their shape. */
    @SubscribeEvent
    public static void outline(RenderHighlightEvent.Block event) {
        BlockPos pos = event.getTarget().getBlockPos();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.level.getBlockEntity(pos) instanceof CairnBlockEntity cairn) || cairn.stones().isEmpty()) {
            return;
        }
        event.setCanceled(true);
        Vec3 camera = event.getCamera().getPosition();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        for (int i = 0; i < cairn.stones().size(); i++) {
            CairnStone stone = cairn.stones().get(i);
            AABB box = stone.box(i);
            pose.pushPose();
            turn(pose, stone);
            LevelRenderer.renderLineBox(pose, lines, box.minX / 16, box.minY / 16, box.minZ / 16,
                    box.maxX / 16, box.maxY / 16, box.maxZ / 16, 0, 0, 0, 0.4F);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void box(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, AABB box, int color, int light, int overlay) {
        float x1 = (float) box.minX;
        float y1 = (float) box.minY;
        float z1 = (float) box.minZ;
        float x2 = (float) box.maxX;
        float y2 = (float) box.maxY;
        float z2 = (float) box.maxZ;
        Face face = new Face(buffer, pose, sprite, color, light, overlay);
        face.draw(Direction.UP, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1);
        face.draw(Direction.DOWN, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2);
        face.draw(Direction.NORTH, x2, y2, z1, x2, y1, z1, x1, y1, z1, x1, y2, z1);
        face.draw(Direction.SOUTH, x1, y2, z2, x1, y1, z2, x2, y1, z2, x2, y2, z2);
        face.draw(Direction.WEST, x1, y2, z1, x1, y1, z1, x1, y1, z2, x1, y2, z2);
        face.draw(Direction.EAST, x2, y2, z2, x2, y1, z2, x2, y1, z1, x2, y2, z1);
    }

    private record Face(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, int color, int light, int overlay) {

        void draw(Direction side, float... corners) {
            for (int i = 0; i < 12; i += 3) {
                float x = corners[i];
                float y = corners[i + 1];
                float z = corners[i + 2];
                float u = side.getAxis() == Direction.Axis.X ? z : x;
                float v = side.getAxis() == Direction.Axis.Y ? z : 16 - y;
                buffer.addVertex(pose, x / 16, y / 16, z / 16).setColor(color).setUv(sprite.getU(u / 16), sprite.getV(v / 16))
                        .setOverlay(overlay).setLight(light).setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
            }
        }
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
