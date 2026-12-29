package com.worldtraveler.explorerstools.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How long the server thinks a player has been floating. At four seconds it kicks them, unless it allows flight. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface FloatingTicksAccessor {

    @Accessor("aboveGroundTickCount")
    void explorerstools$setFloatingTicks(int ticks);
}
