package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;

import java.util.List;

/** The glider. Worn in its own Accessories or Curios slot, or on the chest; {@link Gliders} does the flying. */
public class GliderItem extends Item implements Equipable {

    public static final int DURABILITY = 200;
    /** Undyed canvas. */
    public static final int CANVAS = 0xFFEADFC4;

    public GliderItem(Properties properties) {
        super(properties);
    }

    /** Like an elytra, a glider stops one short of breaking, and is good again once repaired. */
    public static boolean isUsable(ItemStack stack) {
        return stack.getItem() instanceof GliderItem && stack.getDamageValue() < stack.getMaxDamage() - 1;
    }

    /** Opaque ARGB. */
    public static int color(ItemStack stack) {
        return DyedItemColor.getOrDefault(stack, CANVAS);
    }

    /** Opaque ARGB of the wing tips: the banner's own colour, or the canvas without one. */
    public static int tipColor(ItemStack stack) {
        DyeColor banner = stack.get(DataComponents.BASE_COLOR);
        return banner == null ? color(stack) : banner.getTextureDiffuseColor();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!Feature.GLIDER.isEnabled()) {
            if (!level.isClientSide) {
                Feedback.disabled(player);
            }
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.CHEST;
    }

    @Override
    public Holder<SoundEvent> getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_LEATHER;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack material) {
        return material.is(Items.PAPER);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (GliderUpgrade upgrade : GliderUpgrade.values()) {
            if (upgrade.isOn(stack)) {
                tooltip.add(Component.translatable(upgrade.translationKey()).withStyle(ChatFormatting.GOLD));
            }
        }
        DyeColor banner = stack.get(DataComponents.BASE_COLOR);
        if (banner != null) {
            tooltip.add(Component.translatable("block.minecraft." + banner.getName() + "_banner").withStyle(ChatFormatting.GRAY));
        }
    }
}
