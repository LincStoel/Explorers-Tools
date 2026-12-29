package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.registry.ModSerializers;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** A glider and a banner put the banner on both wing tips, as with a shield. A new banner replaces the old one. */
public class GliderBannerRecipe extends CustomRecipe {

    public GliderBannerRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int gliders = 0;
        int banners = 0;
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof GliderItem) {
                gliders++;
            } else if (stack.getItem() instanceof BannerItem) {
                banners++;
            } else if (!stack.isEmpty()) {
                return false;
            }
        }
        return gliders == 1 && banners == 1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack glider = ItemStack.EMPTY;
        ItemStack banner = ItemStack.EMPTY;
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof GliderItem) {
                glider = stack.copyWithCount(1);
            } else if (stack.getItem() instanceof BannerItem) {
                banner = stack;
            }
        }
        if (!glider.isEmpty() && banner.getItem() instanceof BannerItem item) {
            glider.set(DataComponents.BANNER_PATTERNS, banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY));
            glider.set(DataComponents.BASE_COLOR, item.getColor());
        }
        return glider;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModSerializers.GLIDER_BANNER.get();
    }
}
