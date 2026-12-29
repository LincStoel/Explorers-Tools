package com.worldtraveler.explorerstools.compat.jei;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.attunement.Attunement;
import com.worldtraveler.explorerstools.attunement.Attunements;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import com.worldtraveler.explorerstools.item.MossyAmethystItem;
import com.worldtraveler.explorerstools.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * JEI pages for what isn't a crafting recipe: infusing a Mossy Amethyst, binding a Portal Rod,
 * and every compass attunement (the Fortress Finder and any a datapack adds). Only JEI's own
 * plugin discovery loads this package, so the mod runs without JEI. A disabled feature shows no
 * pages, matching its items leaving the creative tab.
 */
@JeiPlugin
public final class ExplorersJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return ExplorersTools.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new JeiCategories.Infusion(gui), new JeiCategories.PortalBinding(gui),
                new JeiCategories.Attuning(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (Feature.SURFACE_WARPER.isEnabled()) {
            registration.addRecipes(JeiRecipes.INFUSION, List.of(new JeiRecipes.Infusion(
                    new ItemStack(ModItems.MOSSY_AMETHYST.get()), new ItemStack(ModItems.SURFACE_WARPER.get()), MossyAmethystItem.INFUSION_LEVELS)));
        }
        if (Feature.PORTAL_RODS.isEnabled()) {
            registration.addRecipes(JeiRecipes.PORTAL_BINDING, List.of(new JeiRecipes.Binding(
                    new ItemStack(ModItems.PORTAL_ROD.get()), new ItemStack(ModItems.CRYING_PORTAL_ROD.get()))));
        }
        if (Feature.COMPASS_ATTUNEMENT.isEnabled()) {
            registration.addRecipes(JeiRecipes.ATTUNEMENT, attunements());
        }
        if (Feature.PICKET_LINE.isEnabled()) {
            registration.addIngredientInfo(ModItems.PICKET_PIN.get(), Component.translatable(ModLang.TIP_PICKET_PIN));
            registration.addIngredientInfo(ModItems.PICKET_LINE.get(), Component.translatable(ModLang.TIP_PICKET_LINE),
                    Component.translatable(ModLang.TIP_PICKET_LINE_TIED));
        }
        if (Feature.GLIDER.isEnabled()) {
            registration.addRecipes(RecipeTypes.ANVIL, gliderUpgrades(registration.getVanillaRecipeFactory()));
        }
    }

    private static List<IJeiAnvilRecipe> gliderUpgrades(IVanillaRecipeFactory factory) {
        List<IJeiAnvilRecipe> recipes = new ArrayList<>();
        ItemStack glider = new ItemStack(ModItems.GLIDER.get());
        for (GliderUpgrade upgrade : GliderUpgrade.values()) {
            List<ItemStack> materials = Arrays.stream(Ingredient.of(upgrade.material()).getItems())
                    .map(stack -> stack.copyWithCount(GliderUpgrade.MATERIAL_COUNT)).toList();
            if (!materials.isEmpty()) {
                ItemStack result = glider.copy();
                upgrade.addTo(result);
                recipes.add(factory.createAnvilRecipe(List.of(glider), materials, List.of(result), ExplorersTools.id("glider/" + upgrade.id())));
            }
        }
        return recipes;
    }

    /** Every attunement the server sent (the registry is synced to clients), in id order. */
    private static List<JeiRecipes.Attuning> attunements() {
        List<JeiRecipes.Attuning> recipes = new ArrayList<>();
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return recipes;
        }
        level.registryAccess().registry(Attunement.REGISTRY).ifPresent(registry -> registry.holders()
                .sorted(Comparator.comparing(holder -> holder.key().location()))
                .forEach(holder -> {
                    Attunement attunement = holder.value();
                    ItemStack result = new ItemStack(Items.COMPASS);
                    result.set(DataComponents.CUSTOM_NAME, Attunements.compassName(attunement));
                    result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                    recipes.add(new JeiRecipes.Attuning(holder.key().location(), attunement,
                            new ItemStack(attunement.item()), result));
                }));
        return recipes;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(JeiRecipes.ATTUNEMENT, Items.COMPASS);
    }
}
