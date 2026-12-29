package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.picket.PicketLines;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A picket line in use can't be moved out of its slot, on either side. */
@Mixin(AbstractContainerMenu.class)
public abstract class MenuLockMixin {

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void explorerstools$lockPicketLine(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (slotId >= 0 && slotId < menu.slots.size() && PicketLines.locks(menu.getSlot(slotId), button, type, player)) {
            ci.cancel();
        }
    }
}
