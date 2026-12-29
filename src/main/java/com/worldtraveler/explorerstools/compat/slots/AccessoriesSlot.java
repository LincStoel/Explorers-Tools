package com.worldtraveler.explorerstools.compat.slots;

import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.registry.ModItems;
import io.wispforest.accessories.api.AccessoriesAPI;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.Accessory;
import io.wispforest.accessories.api.SoundEventData;
import io.wispforest.accessories.api.slot.SlotEntryReference;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The glider slot in Accessories, defined in {@code data/explorerstools/accessories}. Only touched with Accessories loaded. */
public final class AccessoriesSlot {

    private AccessoriesSlot() {
    }

    /**
     * Without an accessory of its own, the glider couldn't be put on with a right click when Accessories' Curios
     * compatibility layer is there: it leaves items in Curios' tags alone unless they have one.
     */
    public static void register() {
        AccessoriesAPI.registerAccessory(ModItems.GLIDER.get(), new Accessory() {
            @Override
            public SoundEventData getEquipSound(ItemStack stack, SlotReference reference) {
                return new SoundEventData(SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 1.0F);
            }
        });
    }

    public static ItemStack find(LivingEntity entity) {
        AccessoriesCapability accessories = AccessoriesCapability.get(entity);
        SlotEntryReference worn = accessories == null ? null
                : accessories.getFirstEquipped(stack -> stack.getItem() instanceof GliderItem);
        return worn == null ? ItemStack.EMPTY : worn.stack();
    }
}
