package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.event.HorseDeathChest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Before a dying horse-family animal drops anything, its saddlebags may be packed into a chest (see
 * {@link HorseDeathChest}). By this point the death can no longer be cancelled, and nothing has dropped yet:
 * whatever is not packed then drops the vanilla way.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDeathChestMixin {

    @Shadow
    protected abstract boolean shouldDropLoot();

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void explorerstools$saddlebagChest(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if ((Object) this instanceof AbstractHorse horse) {
            HorseDeathChest.stash(horse, level, shouldDropLoot() && level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT));
        }
    }
}
