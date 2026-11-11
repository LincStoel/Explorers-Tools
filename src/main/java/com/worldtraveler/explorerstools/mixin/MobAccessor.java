package com.worldtraveler.explorerstools.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A mob's chance to drop what it wears; above 1 means a guaranteed drop (horse armor, llama carpets). */
@Mixin(Mob.class)
public interface MobAccessor {

    @Invoker("getEquipmentDropChance")
    float explorerstools$dropChance(EquipmentSlot slot);
}
