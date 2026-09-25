package com.worldtraveler.explorerstools.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Fortress Finder. What it does is data: {@code data/explorerstools/explorerstools/attunement/fortress_finder.json}
 * (see {@link com.worldtraveler.explorerstools.attunement.Attunement}), so a pack can retarget or restyle it.
 */
public class FortressFinderItem extends Item {

    public FortressFinderItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
