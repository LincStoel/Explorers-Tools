package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.picket.PicketLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As {@link MenuLockMixin}, for the clicks the creative inventory handles by itself, such as throwing an item out. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeLockMixin {

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void explorerstools$lockPicketLine(Slot slot, int slotId, int button, ClickType type, CallbackInfo ci) {
        if (slot != null && PicketLines.locks(slot, button, type, Minecraft.getInstance().player)) {
            ci.cancel();
        }
    }
}
