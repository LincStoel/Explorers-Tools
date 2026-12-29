package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A gliding player holds the bar with both hands and lets their legs trail. */
@Mixin(HumanoidModel.class)
public abstract class GliderPoseMixin<T extends LivingEntity> {

    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Shadow
    @Final
    public ModelPart rightLeg;

    @Shadow
    @Final
    public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void explorerstools$hangFromGlider(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof Player && Gliders.isGliding(entity)) {
            float sway = Mth.sin(age * 0.12F) * 0.06F;
            rightArm.setRotation(-2.7F, 0, Gliders.ARM_LEAN);
            leftArm.setRotation(-2.7F, 0, -Gliders.ARM_LEAN);
            rightLeg.setRotation(0.45F + sway, 0, 0.04F);
            leftLeg.setRotation(0.3F - sway, 0, -0.04F);
        }
    }
}
