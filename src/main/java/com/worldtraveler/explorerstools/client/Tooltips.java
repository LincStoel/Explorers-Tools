package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.item.MossyAmethystItem;
import com.worldtraveler.explorerstools.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/**
 * Usage and crafting tooltips; crafting detail sits behind Shift. Client-only: {@link Screen#hasShiftDown()}
 * reads the keyboard. (The Crying Portal Rod's bound position is added by the item itself.)
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class Tooltips {

    private Tooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> tooltip = event.getToolTip();
        boolean shift = Screen.hasShiftDown();

        if (stack.is(ModItems.MOSSY_AMETHYST.get())) {
            tooltip.add(gray(ModLang.TIP_MOSSY_AMETHYST_USAGE, MossyAmethystItem.INFUSION_LEVELS, experience()));
        } else if (stack.is(ModItems.SURFACE_WARPER.get())) {
            tooltip.add(Component.translatable(ModLang.TIP_SURFACE_WARPER));
            tooltip.add(shift ? gray(ModLang.TIP_SURFACE_WARPER_CRAFTING, MossyAmethystItem.INFUSION_LEVELS, experience())
                    : holdShift(ModLang.HOLD_SHIFT_CRAFTING));
        } else if (stack.is(ModItems.PORTAL_ROD.get())) {
            tooltip.add(Component.translatable(ModLang.TIP_PORTAL_ROD));
            tooltip.add(shift ? gray(ModLang.TIP_PORTAL_ROD_CRAFTING) : holdShift(ModLang.HOLD_SHIFT_CRAFTING));
        } else if (stack.is(ModItems.CRYING_PORTAL_ROD.get())) {
            tooltip.add(Component.translatable(ModLang.TIP_CRYING_PORTAL_ROD));
            tooltip.add(shift ? gray(ModLang.TIP_CRYING_PORTAL_ROD_CRAFTING) : holdShift(ModLang.HOLD_SHIFT_CRAFTING));
        } else if (stack.is(ModItems.FORTRESS_FINDER.get())) {
            tooltip.add(gray(ModLang.TIP_FORTRESS_FINDER_1,
                    Component.translatable(ModLang.TIP_FORTRESS_FINDER_NETHER).withStyle(ChatFormatting.RED),
                    Component.translatable(ModLang.TIP_FORTRESS_FINDER_COMPASS).withStyle(ChatFormatting.AQUA)));
            tooltip.add(Component.translatable(ModLang.TIP_FORTRESS_FINDER_CONSUMED).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component gray(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
    }

    private static Component experience() {
        return Component.translatable(ModLang.TIP_EXPERIENCE).withStyle(ChatFormatting.GREEN);
    }

    /** "Hold Shift for … info." with Shift in yellow. */
    private static Component holdShift(String key) {
        return gray(key, Component.translatable(ModLang.SHIFT_KEY).withStyle(ChatFormatting.YELLOW));
    }
}
