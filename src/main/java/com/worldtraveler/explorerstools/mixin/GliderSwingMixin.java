package com.worldtraveler.explorerstools.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.worldtraveler.explorerstools.client.GliderSway;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swings a gliding player from the bar (see {@link GliderSway}), once what Punchy Moves does to them is undone.
 *
 * <p>Punchy Moves lets go of the angles of a gliding player's limbs when asked (see PunchyMovesPose), but goes on swinging the whole
 * model and its head, and sliding the hips and shoulders about, as it does for a fall. This puts them all back as the game has them,
 * just before the model and the glider over it are drawn.
 * Applied late, so as to come after Punchy Moves.
 */
@Mixin(value = LivingEntityRenderer.class, priority = 2000)
public abstract class GliderSwingMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Shadow
    protected M model;

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0))
    private void explorerstools$rememberPose(T entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                                             CallbackInfo ci, @Share("pose") LocalRef<Matrix4f> before, @Share("normal") LocalRef<Matrix3f> normalBefore) {
        if (explorerstools$hangs(entity)) {
            before.set(new Matrix4f(pose.last().pose()));
            normalBefore.set(new Matrix3f(pose.last().normal()));
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private void explorerstools$holdSteady(T entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                                           CallbackInfo ci, @Share("pose") LocalRef<Matrix4f> before, @Share("normal") LocalRef<Matrix3f> normalBefore) {
        if (before.get() == null) {
            return;
        }
        if (LoadedMods.PUNCHY_MOVES) {
            explorerstools$steady(entity, partialTick, pose, before.get(), normalBefore.get());
        }
        Player gliding = (Player) entity;
        GliderSway.apply(pose, gliding, partialTick);
        if (model instanceof PlayerModel<?> player) {
            float legs = GliderSway.legs(gliding, partialTick);
            player.rightLeg.xRot += legs;
            player.leftLeg.xRot += legs;
            player.rightPants.copyFrom(player.rightLeg);
            player.leftPants.copyFrom(player.leftLeg);
        }
    }

    @Unique
    private void explorerstools$steady(T entity, float partialTick, PoseStack pose, Matrix4f before, Matrix3f normalBefore) {
        pose.last().pose().set(before);
        pose.last().normal().set(normalBefore);
        // As render and PlayerRenderer do for a player who is upright.
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float scale = entity.getScale();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        pose.scale(-1, -1, 1);
        pose.scale(0.9375F, 0.9375F, 0.9375F);
        pose.translate(0, -1.501F, 0);
        if (model instanceof HumanoidModel<?> humanoid) {
            float headYaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot) - bodyYaw);
            // Where vanilla's setupAnim has each joint. The arms and legs keep their angles, from GliderPoseMixin.
            humanoid.head.setPos(0, 0, 0);
            humanoid.body.setPos(0, 0, 0);
            humanoid.rightArm.setPos(-5, 2, 0);
            humanoid.leftArm.setPos(5, 2, 0);
            humanoid.rightLeg.setPos(-1.9F, 12, 0);
            humanoid.leftLeg.setPos(1.9F, 12, 0);
            humanoid.head.setRotation(entity.getViewXRot(partialTick) * Mth.DEG_TO_RAD, headYaw * Mth.DEG_TO_RAD, 0);
            humanoid.hat.copyFrom(humanoid.head);
            if (humanoid instanceof PlayerModel<?> player) {
                player.jacket.copyFrom(player.body);
                player.rightSleeve.copyFrom(player.rightArm);
                player.leftSleeve.copyFrom(player.leftArm);
                player.rightPants.copyFrom(player.rightLeg);
                player.leftPants.copyFrom(player.leftLeg);
            }
        }
    }

    @Unique
    private static boolean explorerstools$hangs(LivingEntity entity) {
        return entity instanceof Player && Gliders.isGliding(entity) && !LivingEntityRenderer.isEntityUpsideDown(entity);
    }
}
