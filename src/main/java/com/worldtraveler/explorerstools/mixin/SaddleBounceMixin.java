package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.client.SaddleBounce;
import com.worldtraveler.explorerstools.config.ClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the camera for {@link SaddleBounce}: NeoForge's camera event can only turn it. Off along with View Bobbing, or by config. */
@Mixin(Camera.class)
public abstract class SaddleBounceMixin {

    @Shadow
    private Vec3 position;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", ordinal = 0, shift = At.Shift.AFTER))
    private void explorerstools$saddleBounce(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
                                             float partialTick, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (entity == minecraft.player && entity.isPassenger() && minecraft.options.bobView().get()
                && ClientConfig.SADDLE_LANDING_CAMERA_BOUNCE.get()) {
            double offset = SaddleBounce.offset(entity, partialTick);
            if (offset != 0) {
                setPosition(position.x, position.y + offset, position.z);
            }
        }
    }
}
