package com.worldtraveler.explorerstools.compat.jei;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.attunement.Attunement;
import com.worldtraveler.explorerstools.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** The three JEI categories: Infusion, Portal Binding and Compass Attunement. */
final class JeiCategories {

    private static final int SLOT_Y = 4;

    private JeiCategories() {
    }

    /** One input, an arrow, one output, centred. */
    private static void oneToOne(IRecipeLayoutBuilder builder, ItemStack input, ItemStack output) {
        builder.addSlot(RecipeIngredientRole.INPUT, 38, SLOT_Y).setStandardSlotBackground().addItemStack(input);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 94, SLOT_Y).setOutputSlotBackground().addItemStack(output);
    }

    static final class Infusion extends TextCategory<JeiRecipes.Infusion> {
        Infusion(IGuiHelper gui) {
            super(JeiRecipes.INFUSION, Component.translatable(ModLang.JEI_INFUSION), gui.createDrawableItemLike(ModItems.MOSSY_AMETHYST.get()), 2);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, JeiRecipes.Infusion recipe, IFocusGroup focuses) {
            oneToOne(builder, recipe.input(), recipe.output());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, JeiRecipes.Infusion recipe, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(62, SLOT_Y);
        }

        @Override
        List<Component> lines(JeiRecipes.Infusion recipe) {
            return List.of(Component.translatable(ModLang.JEI_INFUSION_HOW),
                    Component.translatable(ModLang.JEI_INFUSION_COST, recipe.levels()));
        }
    }

    static final class PortalBinding extends TextCategory<JeiRecipes.Binding> {
        PortalBinding(IGuiHelper gui) {
            super(JeiRecipes.PORTAL_BINDING, Component.translatable(ModLang.JEI_PORTAL_BINDING), gui.createDrawableItemLike(ModItems.PORTAL_ROD.get()), 2);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, JeiRecipes.Binding recipe, IFocusGroup focuses) {
            oneToOne(builder, recipe.input(), recipe.output());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, JeiRecipes.Binding recipe, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(62, SLOT_Y);
        }

        @Override
        List<Component> lines(JeiRecipes.Binding recipe) {
            return List.of(Component.translatable(ModLang.JEI_PORTAL_BINDING_HOW), Component.translatable(ModLang.JEI_PORTAL_BINDING_WHERE));
        }
    }

    static final class Attuning extends TextCategory<JeiRecipes.Attuning> {
        Attuning(IGuiHelper gui) {
            super(JeiRecipes.ATTUNEMENT, Component.translatable(ModLang.JEI_ATTUNEMENT), gui.createDrawableItemLike(Items.COMPASS), 4);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, JeiRecipes.Attuning recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 20, SLOT_Y).setStandardSlotBackground().addItemStack(recipe.item());
            builder.addSlot(RecipeIngredientRole.INPUT, 56, SLOT_Y).setStandardSlotBackground().addItemStack(new ItemStack(Items.COMPASS));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 112, SLOT_Y).setOutputSlotBackground().addItemStack(recipe.result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, JeiRecipes.Attuning recipe, IFocusGroup focuses) {
            builder.addRecipePlusSignWidget().setPosition(39, SLOT_Y + 2);
            builder.addRecipeArrowWidget().setPosition(80, SLOT_Y);
        }

        @Override
        List<Component> lines(JeiRecipes.Attuning recipe) {
            Attunement attunement = recipe.attunement();
            List<Component> lines = new ArrayList<>();
            Component targets = attunement.targetName().orElseGet(() -> Component.literal(attunement.structures().stream()
                    .map(target -> pretty(target.id().getPath())).distinct().collect(Collectors.joining(", "))));
            lines.add(Component.translatable(ModLang.JEI_ATTUNEMENT_TARGETS, targets));
            lines.add(attunement.dimensions().isEmpty() ? Component.translatable(ModLang.JEI_ATTUNEMENT_ANYWHERE)
                    : Component.translatable(ModLang.JEI_ATTUNEMENT_ONLY_IN,
                    attunement.dimensions().stream().map(ResourceKey::location).map(id -> pretty(id.getPath())).collect(Collectors.joining(", "))));
            lines.add(Component.translatable(attunement.consume() ? ModLang.JEI_ATTUNEMENT_CONSUMED : ModLang.JEI_ATTUNEMENT_KEPT));
            return lines;
        }
    }

    /** "the_nether" to "The Nether", "fortress_finder_targets" to "Fortress Finder Targets". */
    static String pretty(String path) {
        String last = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String word : last.split("_")) {
            if (!word.isEmpty()) {
                out.append(out.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
            }
        }
        return out.toString();
    }
}
