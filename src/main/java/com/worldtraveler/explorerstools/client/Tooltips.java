package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.attunement.Attunement;
import com.worldtraveler.explorerstools.attunement.Attunements;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.item.MossyAmethystItem;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import com.worldtraveler.explorerstools.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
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
        } else if (stack.is(ModItems.GLIDER.get())) {
            tooltip.add(Component.translatable(ModLang.TIP_GLIDER));
            if (shift) {
                for (GliderUpgrade upgrade : GliderUpgrade.values()) {
                    tooltip.add(gray(upgrade.translationKey() + ".how", GliderUpgrade.MATERIAL_COUNT));
                }
                tooltip.add(gray(ModLang.TIP_GLIDER_CRAFTING));
            } else {
                tooltip.add(holdShift(ModLang.HOLD_SHIFT_CRAFTING));
            }
        } else if (stack.is(ModItems.PICKET_PIN.get())) {
            tooltip.add(Component.translatable(ModLang.TIP_PICKET_PIN));
        } else if (stack.is(ModItems.PICKET_LINE.get())) {
            tooltip.add(Component.translatable(stack.has(ModDataComponents.PICKET_TIE.get()) ? ModLang.TIP_PICKET_LINE_TIED : ModLang.TIP_PICKET_LINE));
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        // Any attunement item, the Fortress Finder or one a datapack defines.
        if (Feature.COMPASS_ATTUNEMENT.isEnabled()) {
            Attunements.forItem(minecraft.level.registryAccess(), stack).ifPresent(holder -> {
                Attunement attunement = holder.value();
                attunement.description().ifPresent(tooltip::add);
                if (attunement.consume()) {
                    tooltip.add(Component.translatable(ModLang.TIP_CONSUMED).withStyle(ChatFormatting.DARK_GRAY));
                }
            });
        }
        addDistance(stack, tooltip, minecraft.player);
    }

    /** On a compass an attunement pointed: roughly how far its target is. */
    private static void addDistance(ItemStack stack, List<Component> tooltip, Player player) {
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        if (player == null || tracker == null || !stack.has(ModDataComponents.ATTUNED.get()) || tracker.target().isEmpty()) {
            return;
        }
        GlobalPos target = tracker.target().get();
        if (target.dimension() != player.level().dimension()) {
            tooltip.add(Component.translatable(ModLang.TIP_ATTUNED_ELSEWHERE).withStyle(ChatFormatting.GRAY));
            return;
        }
        BlockPos pos = target.pos();
        double dx = pos.getX() + 0.5 - player.getX();
        double dz = pos.getZ() + 0.5 - player.getZ();
        long rounded = Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10;
        tooltip.add(Component.translatable(ModLang.TIP_ATTUNED_DISTANCE, rounded).withStyle(ChatFormatting.GRAY));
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
