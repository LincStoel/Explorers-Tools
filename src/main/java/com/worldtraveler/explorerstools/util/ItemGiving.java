package com.worldtraveler.explorerstools.util;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Turning one item of a held stack into something else, the way a lodestone attunes a compass. */
public final class ItemGiving {

    private ItemGiving() {
    }

    /**
     * Replaces one item of the stack in {@code hand} with {@code result}. A single item is swapped in
     * place; otherwise the stack shrinks by one and the result goes into the inventory, or on the
     * ground at the player's feet when the inventory is full.
     */
    public static void convertOne(Player player, InteractionHand hand, ItemStack result) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getCount() <= 1) {
            player.setItemInHand(hand, result);
            return;
        }
        held.shrink(1);
        if (!player.getInventory().add(result)) {
            player.drop(result, false);
        }
    }
}
