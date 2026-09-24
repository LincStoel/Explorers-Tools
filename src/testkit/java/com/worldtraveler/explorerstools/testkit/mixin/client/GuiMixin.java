package com.worldtraveler.explorerstools.testkit.mixin.client;

import com.worldtraveler.explorerstools.testkit.client.ClientProbe;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Logs every action-bar line, including ones the client shows by itself (no packet, so no chat event). */
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Inject(method = "setOverlayMessage", at = @At("HEAD"))
    private void ettest$logOverlay(Component message, boolean animateColor, CallbackInfo ci) {
        ClientProbe.logGui(message);
    }
}
