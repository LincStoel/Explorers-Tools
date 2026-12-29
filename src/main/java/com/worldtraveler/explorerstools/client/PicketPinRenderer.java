package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.picket.PicketPinEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** The square head of a pin, 4 pixels wide and 1 proud of its block. */
public class PicketPinRenderer extends EntityRenderer<PicketPinEntity> {

    static final ModelLayerLocation LAYER = new ModelLayerLocation(ExplorersTools.id("picket_pin"), "main");
    private static final ResourceLocation TEXTURE = ExplorersTools.id("textures/entity/picket_pin.png");

    private final ModelPart head;

    public PicketPinRenderer(EntityRendererProvider.Context context) {
        super(context);
        head = context.bakeLayer(LAYER);
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2, 0, -2, 4, 1, 4), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public void render(PicketPinEntity pin, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(pin.face().getRotation());
        pose.translate(0, -PicketPinEntity.OFFSET, 0);
        head.render(pose, buffers.getBuffer(RenderType.entitySolid(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(pin, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PicketPinEntity pin) {
        return TEXTURE;
    }
}
