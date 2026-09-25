package com.worldtraveler.explorerstools.compat.jei;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** A category laid out as a row of slots on top and a few centred lines of text below. */
abstract class TextCategory<T> extends AbstractRecipeCategory<T> {

    static final int WIDTH = 150;
    static final int TEXT_TOP = 26;
    private static final int LINE_HEIGHT = 10;
    private static final int TEXT_COLOR = 0xFF404040;

    TextCategory(RecipeType<T> type, Component title, IDrawable icon, int lines) {
        super(type, title, icon, WIDTH, TEXT_TOP + lines * LINE_HEIGHT);
    }

    /** The text under the slots. */
    abstract List<Component> lines(T recipe);

    @Override
    public void draw(T recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        int y = TEXT_TOP;
        // Long lines wrap rather than being cut off; the category's height has room for one extra line.
        for (Component line : lines(recipe)) {
            for (var part : font.split(line, WIDTH)) {
                graphics.drawString(font, part, (WIDTH - font.width(part)) / 2, y, TEXT_COLOR, false);
                y += LINE_HEIGHT;
            }
        }
    }
}
