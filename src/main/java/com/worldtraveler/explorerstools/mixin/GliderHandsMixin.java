package com.worldtraveler.explorerstools.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With both hands on the glider's bar, what they held is put away. */
@Mixin(ItemInHandLayer.class)
public abstract class GliderHandsMixin {

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void explorerstools$emptyHands(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing,
                                           float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (Gliders.isGliding(entity)) {
            ci.cancel();
        }
    }
}
