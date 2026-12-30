package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** The open glider over a gliding player. */
public class GliderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public GliderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        player.getExistingData(ModAttachments.GLIDE).ifPresent(glide -> {
            pose.pushPose();
            GliderSway.undo(pose, player, partialTick);
            GliderRenderer.render(pose, buffers, light, glide, player, partialTick, true);
            pose.popPose();
        });
    }
}
