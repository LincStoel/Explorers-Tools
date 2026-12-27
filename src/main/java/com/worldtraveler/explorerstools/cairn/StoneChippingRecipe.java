package com.worldtraveler.explorerstools.cairn;

import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.registry.ModSerializers;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A pickaxe and a block of {@code #explorerstools:cairn_stones} make nine small stones of its colour. The pickaxe wears by one. */
public class StoneChippingRecipe extends CustomRecipe {

    private static final int YIELD = 9;

    public StoneChippingRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static boolean isStone(ItemStack stack) {
        return stack.is(ModTags.CAIRN_STONES) && stack.getItem() instanceof BlockItem;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int stones = 0;
        int pickaxes = 0;
        for (ItemStack stack : input.items()) {
            if (isStone(stack)) {
                stones++;
            } else if (stack.is(ItemTags.PICKAXES)) {
                pickaxes++;
            } else if (!stack.isEmpty()) {
                return false;
            }
        }
        return stones == 1 && pickaxes == 1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (ItemStack stack : input.items()) {
            if (isStone(stack)) {
                return SmallStoneItem.of(BuiltInRegistries.BLOCK.getKey(((BlockItem) stack.getItem()).getBlock())).copyWithCount(YIELD);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(ItemTags.PICKAXES)) {
                ItemStack worn = stack.copyWithCount(1);
                if (worn.isDamageableItem()) {
                    worn.setDamageValue(worn.getDamageValue() + 1);
                }
                left.set(i, worn.isDamageableItem() && worn.getDamageValue() >= worn.getMaxDamage() ? ItemStack.EMPTY : worn);
            } else {
                left.set(i, stack.getCraftingRemainingItem());
            }
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    // What the recipe book and JEI show.

    @Override
    public boolean isSpecial() {
        return false;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(ItemTags.PICKAXES), Ingredient.of(ModTags.CAIRN_STONES));
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return SmallStoneItem.of(SmallStoneItem.DEFAULT_SOURCE).copyWithCount(YIELD);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModSerializers.STONE_CHIPPING.get();
    }
}
