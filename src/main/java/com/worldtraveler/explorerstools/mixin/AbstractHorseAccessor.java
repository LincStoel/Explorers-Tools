package com.worldtraveler.explorerstools.mixin;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The saddle-and-saddlebag container, which vanilla keeps protected. */
@Mixin(AbstractHorse.class)
public interface AbstractHorseAccessor {

    @Accessor("inventory")
    SimpleContainer explorerstools$inventory();
}
