package com.worldtraveler.explorerstools.compat.jei;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.attunement.Attunement;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The "recipes" JEI shows for things that aren't crafting recipes. */
final class JeiRecipes {

    /** Hold use with a Mossy Amethyst: it becomes a Surface Warper, for experience levels. */
    record Infusion(ItemStack input, ItemStack output, int levels) {
    }

    /** Use a Portal Rod on a nether portal, in the Nether: it becomes a bound Crying Portal Rod. */
    record Binding(ItemStack input, ItemStack output) {
    }

    /** A datapack attunement: its item plus a compass make a named, attuned compass. */
    record Attuning(ResourceLocation id, Attunement attunement, ItemStack item, ItemStack result) {
    }

    static final RecipeType<Infusion> INFUSION = RecipeType.create(ExplorersTools.MOD_ID, "infusion", Infusion.class);
    static final RecipeType<Binding> PORTAL_BINDING = RecipeType.create(ExplorersTools.MOD_ID, "portal_binding", Binding.class);
    static final RecipeType<Attuning> ATTUNEMENT = RecipeType.create(ExplorersTools.MOD_ID, "attunement", Attuning.class);

    private JeiRecipes() {
    }
}
