package com.worldtraveler.explorerstools.mixin;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Parts of the horse family that vanilla keeps protected. */
@Mixin(AbstractHorse.class)
public interface AbstractHorseAccessor {

    /** The saddle-and-saddlebag container. */
    @Accessor("inventory")
    SimpleContainer explorerstools$inventory();

    /** What an ordinary right click does to get on: the horse stops grazing or rearing, and the player faces its way. */
    @Invoker("doPlayerRide")
    void explorerstools$mount(Player player);
}
