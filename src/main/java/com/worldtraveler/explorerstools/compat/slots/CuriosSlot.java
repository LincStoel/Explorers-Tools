package com.worldtraveler.explorerstools.compat.slots;

import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** The glider slot in Curios, defined in {@code data/explorerstools/curios}. Only touched with Curios loaded and Accessories not. */
public final class CuriosSlot {

    private CuriosSlot() {
    }

    /** Lets a right click put the glider on. */
    public static void register() {
        CuriosApi.registerCurio(ModItems.GLIDER.get(), new ICurioItem() {
            @Override
            public boolean canEquipFromUse(SlotContext context, ItemStack stack) {
                return true;
            }

            @Override
            public ICurio.SoundInfo getEquipSound(SlotContext context, ItemStack stack) {
                return new ICurio.SoundInfo(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.0F);
            }
        });
    }

    public static ItemStack find(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
                .flatMap(curios -> curios.findFirstCurio(stack -> stack.getItem() instanceof GliderItem))
                .map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }
}
