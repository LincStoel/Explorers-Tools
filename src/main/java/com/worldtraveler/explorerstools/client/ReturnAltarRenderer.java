package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.altar.ReturnAltarBlockEntity;
import com.worldtraveler.explorerstools.altar.Returns;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.Optional;

/** The framed price floating over the statue's head, for a player with a death to return to. The statue is a block model. */
public class ReturnAltarRenderer implements BlockEntityRenderer<ReturnAltarBlockEntity> {

    private static final int TICKS_PER_ITEM = 50;
    private static final int SWAP_TICKS = 6;
    private static final float HALF_HEIGHT = 0.21F;
    private static final float BORDER = 0.025F;
    private static final float ITEM_SIZE = 0.32F;
    private static final float TEXT_SCALE = 0.02F;
    private static final int BACK = 0x1A1208;
    private static final int GOLD = 0xF2C230;

    private final ItemRenderer items;
    private final Font font;

    public ReturnAltarRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
        font = context.getFont();
    }

    @Override
    public void render(ReturnAltarBlockEntity altar, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float fade = altar.fade(partialTick);
        Optional<HolderSet.Named<Item>> offerings = BuiltInRegistries.ITEM.getTag(Returns.OFFERINGS);
        if (fade <= 0.05F || altar.getLevel() == null || offerings.isEmpty() || offerings.get().size() == 0) {
            return;
        }
        float time = altar.getLevel().getGameTime() % 72000 + partialTick;
        String text = "x " + altar.price();
        float textWidth = font.width(text) * TEXT_SCALE;
        float half = (ITEM_SIZE + 0.05F + textWidth) / 2 + 0.07F;

        pose.pushPose();
        pose.translate(0.5, 2.36 + Mth.sin(time * 0.06F) * 0.03 + (fade - 1) * 0.15, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Minecraft.getInstance().gameRenderer.getMainCamera().getYRot()));
        // From here +x is the viewer's right, and +z is toward them.
        Matrix4f matrix = pose.last().pose();
        VertexConsumer quads = buffers.getBuffer(RenderType.textBackground());
        int back = (int) (fade * 200) << 24 | BACK;
        int gold = (int) (fade * 255) << 24 | GOLD;
        quad(quads, matrix, -half, -HALF_HEIGHT, half, HALF_HEIGHT, back);
        quad(quads, matrix, -half - BORDER, HALF_HEIGHT, half + BORDER, HALF_HEIGHT + BORDER, gold);
        quad(quads, matrix, -half - BORDER, -HALF_HEIGHT - BORDER, half + BORDER, -HALF_HEIGHT, gold);
        quad(quads, matrix, -half - BORDER, -HALF_HEIGHT, -half, HALF_HEIGHT, gold);
        quad(quads, matrix, half, -HALF_HEIGHT, half + BORDER, HALF_HEIGHT, gold);

        // Items can't be drawn half transparent, so they grow in, and shrink out as the next one takes over.
        int count = offerings.get().size();
        float inTurn = time % TICKS_PER_ITEM;
        float swap = count == 1 ? 1 : Mth.clamp(Math.min(inTurn, TICKS_PER_ITEM - inTurn) / SWAP_TICKS, 0, 1);
        ItemStack shown = new ItemStack(offerings.get().get((int) (time / TICKS_PER_ITEM) % count));
        pose.pushPose();
        pose.translate(-half + 0.07F + ITEM_SIZE / 2, 0, 0.03);
        float size = ITEM_SIZE * fade * swap;
        pose.scale(size, size, size * 0.1F + 0.001F);
        items.renderStatic(shown, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, altar.getLevel(), 0);
        pose.popPose();

        pose.pushPose();
        pose.translate(-half + 0.07F + ITEM_SIZE + 0.05F, font.lineHeight * TEXT_SCALE / 2 - 0.01F, 0.03);
        pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
        font.drawInBatch(text, 0, 0, (int) (fade * 255) << 24 | 0xFFFFFF, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
        pose.popPose();
    }

    private static void quad(VertexConsumer buffer, Matrix4f matrix, float x1, float y1, float x2, float y2, int color) {
        buffer.addVertex(matrix, x1, y1, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x2, y1, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x2, y2, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x1, y2, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }

    /** The panel is above the block, so the block alone would be culled too early. */
    @Override
    public AABB getRenderBoundingBox(ReturnAltarBlockEntity altar) {
        return new AABB(altar.getBlockPos()).expandTowards(0, 2, 0).inflate(0.5);
    }
}
