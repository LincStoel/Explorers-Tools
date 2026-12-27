package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.mixin.AbstractHorseAccessor;
import com.worldtraveler.explorerstools.mixin.MobAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

/**
 * A horse-family animal (horse, donkey, mule, llama, camel, modded kin) that dies carrying saddlebags with something
 * in them, or wearing armor or a carpet, leaves a chest where it fell holding all of it, saddle included: the
 * saddlebag's own chest becomes that chest. With only a saddle, or empty saddlebags and nothing worn, or no
 * saddlebags at all, it drops its things the vanilla way.
 */
public final class HorseDeathChest {

    /** How far from where the animal died the chest may be set instead, in blocks. */
    private static final int PLACE_REACH = 2;

    private HorseDeathChest() {
    }

    /**
     * Packs the animal's belongings into a chest before it drops anything. {@code dropsLoot} is whether vanilla
     * would drop what it wears (loot is on and the doMobLoot rule allows it); worn things are left out otherwise.
     */
    public static void stash(AbstractHorse horse, ServerLevel level, boolean dropsLoot) {
        if (!Feature.HORSE_DEATH_CHEST.isEnabled() || horse.getInventoryColumns() <= 0) {
            return;
        }
        SimpleContainer inventory = ((AbstractHorseAccessor) horse).explorerstools$inventory();
        if (inventory == null) {
            return;
        }

        List<Runnable> clears = new ArrayList<>();
        List<ItemStack> stacks = new ArrayList<>();
        boolean bagHasItems = false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (drops(stack)) {
                stacks.add(stack);
                int slot = i;
                clears.add(() -> inventory.setItem(slot, ItemStack.EMPTY));
                bagHasItems |= i != AbstractHorse.INV_SLOT_SADDLE;
            }
        }
        boolean wearsSomething = false;
        if (dropsLoot) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = horse.getItemBySlot(slot);
                if (drops(stack) && ((MobAccessor) horse).explorerstools$dropChance(slot) > 1.0F) {
                    stacks.add(stack);
                    clears.add(() -> horse.setItemSlot(slot, ItemStack.EMPTY));
                    wearsSomething = true;
                }
            }
        }
        if (!bagHasItems && !wearsSomething) {
            return;
        }

        int packed = placeChest(level, horse.position().add(0, 0.5, 0), horse.getDirection().getOpposite(), stacks);
        if (packed == 0) {
            return;
        }
        MilestoneTrigger.awardNear(level, horse.position(), Milestone.SADDLEBAG_CHEST);
        // Anything that didn't fit (a modded saddlebag bigger than a chest) stays on the animal and drops loose.
        for (int i = 0; i < packed; i++) {
            clears.get(i).run();
        }
        if (horse instanceof AbstractChestedHorse chested) {
            chested.setChest(false);
        }
    }

    /** Whether vanilla would drop this stack at all: curse of vanishing and its kin just vanish. */
    private static boolean drops(ItemStack stack) {
        return !stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP);
    }

    /**
     * Sets a chest as near {@code at} as there's room for one, within a couple of blocks, nearest first, and fills
     * it from {@code items}; one set in water is waterlogged. Returns how many of the items went in: 0, setting
     * nothing, if there's nowhere to put it.
     */
    private static int placeChest(ServerLevel level, Vec3 at, Direction facing, List<ItemStack> items) {
        BlockPos centre = BlockPos.containing(at);
        Optional<BlockPos> spot = StreamSupport.stream(
                        BlockPos.withinManhattan(centre, PLACE_REACH, PLACE_REACH, PLACE_REACH).spliterator(), false)
                .map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(at)))
                .filter(pos -> level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                        && level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced())
                .findFirst();
        if (spot.isEmpty()) {
            return 0;
        }
        BlockPos pos = spot.get();
        BlockState chest = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, facing)
                .setValue(ChestBlock.WATERLOGGED, level.getFluidState(pos).is(Fluids.WATER));
        level.setBlockAndUpdate(pos, chest);
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            level.removeBlock(pos, false);
            return 0;
        }
        int packed = Math.min(items.size(), container.getContainerSize());
        for (int i = 0; i < packed; i++) {
            container.setItem(i, items.get(i).copy());
        }
        container.setChanged();
        return packed;
    }
}
