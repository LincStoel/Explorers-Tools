package com.worldtraveler.explorerstools.picket;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** A lead with a pin on its end. Tying it to an animal is {@link PicketLines#interact}. */
public class PicketLineItem extends Item {

    /** How long after joining a line waits for its animal to load. */
    private static final int JOIN_TICKS = 200;

    public PicketLineItem(Properties properties) {
        super(properties);
    }

    /** Names the animal it is tied to, to tell several lines apart. */
    @Override
    public Component getName(ItemStack stack) {
        PicketTie tie = stack.get(ModDataComponents.PICKET_TIE.get());
        return tie == null ? super.getName(stack) : Component.translatable(ModLang.PICKET_LINE_TIED, tie.name());
    }

    /** On top of a fence post the pin goes in before the fence can take the player's leads. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return PicketPinEntity.isOnFencePost(context) ? useOn(context) : InteractionResult.PASS;
    }

    /** Pins the animal down, along with everything else the player has on a lead, as a fence post would. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        ItemStack line = context.getItemInHand();
        if (!line.has(ModDataComponents.PICKET_TIE.get()) || !(context.getPlayer() instanceof Player player)) {
            return InteractionResult.PASS;
        }
        if (!PicketPinEntity.canPlace(context)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Mob animal = PicketLines.led(line, player);
        if (animal == null) {
            return InteractionResult.FAIL;
        }
        PicketPinEntity pin = PicketPinEntity.at(context);
        if (animal.distanceTo(pin) > PicketLines.REACH) {
            PicketLines.tooFar(player);
            return InteractionResult.FAIL;
        }
        List<Entity> others = PicketLines.onLeads(level, pin.position(), player);
        others.removeIf(other -> other.distanceTo(pin) > PicketLines.REACH);
        pin.setLine(animal);
        level.addFreshEntity(pin);
        animal.setLeashedTo(pin, true);
        PicketLines.leashAll(others, pin);
        // Not shrink(): in creative, vanilla puts the count back after a click, and there would be two lines.
        player.setItemInHand(context.getHand(), ItemStack.EMPTY);
        pin.playSound(SoundEvents.LEASH_KNOT_PLACE);
        MilestoneTrigger.award((ServerPlayer) player, Milestone.PICKETED);
        if (PicketPinEntity.isOnFencePost(context)) {
            MilestoneTrigger.award((ServerPlayer) player, Milestone.PICKET_ON_FENCE);
        }
        return InteractionResult.CONSUME;
    }

    /** A line whose animal got away is an ordinary one again. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && stack.has(ModDataComponents.PICKET_TIE.get()) && entity.tickCount > JOIN_TICKS
                && entity instanceof Player player && PicketLines.led(stack, player) == null) {
            stack.remove(ModDataComponents.PICKET_TIE.get());
        }
    }

    /** In use, it stays in its slot; see {@link PicketLines#locks}. */
    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return !stack.has(ModDataComponents.PICKET_TIE.get());
    }

    /** Nor does picking a block push it out of the hotbar. */
    @Override
    public boolean isNotReplaceableByPickAction(ItemStack stack, Player player, int inventorySlot) {
        return stack.has(ModDataComponents.PICKET_TIE.get()) || super.isNotReplaceableByPickAction(stack, player, inventorySlot);
    }
}
