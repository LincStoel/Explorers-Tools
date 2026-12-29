package com.worldtraveler.explorerstools.picket;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Picket lines tie animals with vanilla's own leash, so following, pulling and snapping are vanilla's. What differs is
 * where the item is. It stays in the inventory of whoever leads the animal, marked with a {@link PicketTie}, until a
 * {@link PicketPinEntity} takes it over. The animal is marked {@link ModAttachments#PICKETED} all the while, so that
 * its leash never drops a lead: exactly one of the player, the pin and the ground has the line at any time.
 */
public final class PicketLines {

    /** Past this, vanilla snaps a leash. */
    static final double REACH = 10;
    /** A saved animal waits this long for its pin or player to load too. Vanilla gives up at 100, and drops a lead. */
    private static final int LOAD_TICKS = 95;

    private PicketLines() {
    }

    // The line in a player's inventory

    public static boolean isTiedTo(ItemStack stack, Entity animal) {
        PicketTie tie = stack.get(ModDataComponents.PICKET_TIE.get());
        return tie != null && tie.animal().equals(animal.getUUID());
    }

    /** The player's line to this animal, if they lead it by one. Works on either side. */
    @Nullable
    private static ItemStack lineTo(Player player, Entity animal) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isTiedTo(inventory.getItem(slot), animal)) {
                return inventory.getItem(slot);
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        return isTiedTo(carried, animal) ? carried : null;
    }

    /** Whether this is one of the player's own slots, with a line in use in it. */
    public static boolean isLocked(Slot slot, Player player) {
        return slot.container == player.getInventory() && slot.getItem().has(ModDataComponents.PICKET_TIE.get());
    }

    /**
     * Whether a click in an inventory would move a line that is in use, which is locked to its slot. Only the off hand
     * key still moves it, between the off hand and the player's own slots.
     */
    public static boolean locks(Slot slot, int button, ClickType type, Player player) {
        Inventory inventory = player.getInventory();
        boolean own = slot.container == inventory;
        boolean inUse = isLocked(slot, player);
        if (type == ClickType.SWAP) {
            return (inUse || inventory.getItem(button).has(ModDataComponents.PICKET_TIE.get())) && !(own && button == Inventory.SLOT_OFFHAND);
        }
        return inUse && type != ClickType.QUICK_CRAFT;
    }

    static void tie(ItemStack line, Mob animal, Player player) {
        line.set(ModDataComponents.PICKET_TIE.get(), new PicketTie(animal.getUUID(), animal.getName()));
        animal.setData(ModAttachments.PICKETED, true);
        animal.setLeashedTo(player, true);
    }

    private static void untie(Player player, Entity animal) {
        ItemStack line = lineTo(player, animal);
        if (line != null) {
            line.remove(ModDataComponents.PICKET_TIE.get());
        }
    }

    /** The animal this line is tied to, if this player really does lead it. */
    @Nullable
    static Mob led(ItemStack line, Player player) {
        PicketTie tie = line.get(ModDataComponents.PICKET_TIE.get());
        return tie != null && player.level() instanceof ServerLevel level && level.getEntity(tie.animal()) instanceof Mob animal
                && isPicketed(animal) && animal.getLeashHolder() == player ? animal : null;
    }

    // Animals

    static boolean isPicketed(Entity entity) {
        return entity.hasData(ModAttachments.PICKETED);
    }

    /** Takes the leash off an animal, dropping nothing. */
    static void free(Mob animal) {
        animal.removeData(ModAttachments.PICKETED);
        animal.dropLeash(true, false);
    }

    /** Whatever the holder has on ordinary leads. Server only: clients don't know which animals are picketed. */
    static List<Entity> onLeads(Level level, Vec3 around, Entity holder) {
        return level.getEntitiesOfClass(Entity.class, AABB.ofSize(around, 2 * REACH + 4, 2 * REACH + 4, 2 * REACH + 4),
                entity -> entity instanceof Leashable leashable && leashable.getLeashHolder() == holder && !isPicketed(entity));
    }

    static void leashAll(List<Entity> animals, Entity holder) {
        animals.forEach(animal -> ((Leashable) animal).setLeashedTo(holder, true));
    }

    /** Right clicking an animal, before the animal's own reaction. Null leaves it to vanilla. */
    @Nullable
    public static InteractionResult interact(Mob animal, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = player.level().isClientSide;
        if (animal.getLeashHolder() == player && lineTo(player, animal) != null) {
            if (!isTiedTo(held, animal)) {
                // Vanilla would let go of the animal. Passing on lets a player get on a horse they lead.
                return InteractionResult.PASS;
            }
            if (!client) {
                untie(player, animal);
                free(animal);
                animal.playSound(SoundEvents.LEASH_KNOT_BREAK);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!held.is(ModItems.PICKET_LINE.get()) || held.has(ModDataComponents.PICKET_TIE.get()) || !animal.canHaveALeashAttachedToIt()) {
            return null;
        }
        if (!Feature.PICKET_LINE.isEnabled()) {
            if (!client) {
                Feedback.disabled(player);
            }
            return InteractionResult.FAIL;
        }
        if (!client) {
            tie(held, animal, player);
            animal.playSound(SoundEvents.LEASH_KNOT_PLACE);
        }
        return InteractionResult.sidedSuccess(client);
    }

    /**
     * Vanilla is about to take the leash off this entity: it died, strayed too far, or its holder is gone. Returns
     * whether vanilla should still drop a lead.
     */
    public static boolean onLeashDropped(Entity entity, boolean dropLead) {
        if (entity.level().isClientSide || !(entity instanceof Mob animal) || !isPicketed(animal)) {
            return dropLead;
        }
        Entity holder = animal.getLeashData() == null ? null : animal.getLeashData().leashHolder;
        if (holder == null) {
            return dropLead;
        }
        animal.removeData(ModAttachments.PICKETED);
        if (holder instanceof Player player) {
            untie(player, animal);
        } else if (holder instanceof PicketPinEntity pin) {
            pin.onSnapped(animal);
        }
        return false;
    }

    /** Keeps the animal's mark, its leash and the line in step, whatever a player, a command or another mod did to one of them. */
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob animal) || animal.level().isClientSide || !isPicketed(animal)) {
            return;
        }
        Leashable.LeashData leash = animal.getLeashData();
        if (leash == null) {
            animal.removeData(ModAttachments.PICKETED);
            return;
        }
        Entity holder = leash.leashHolder;
        if (holder == null) {
            if (animal.tickCount >= LOAD_TICKS) {
                free(animal);
                animal.setLeashData(null);
            }
            return;
        }
        for (Entity passenger : animal.getPassengers()) {
            if (passenger instanceof Player rider) {
                onMounted(animal, rider, holder);
                return;
            }
        }
        if (holder instanceof PicketPinEntity pin) {
            if (!pin.isRemoved() && !pin.holds(animal)) {
                free(animal);
            }
        } else if (holder instanceof Player player) {
            // The creative inventory keeps what is on the cursor to the client, so there a missing line means nothing.
            if (player.level() != animal.level()) {
                untie(player, animal);
                free(animal);
            } else if (!player.isRemoved() && !player.hasInfiniteMaterials() && lineTo(player, animal) == null) {
                free(animal);
            }
        } else {
            // Another mod tied it to something else, by an ordinary leash.
            animal.removeData(ModAttachments.PICKETED);
        }
    }

    /** Getting on hands the rider a pinned line, and anything else tied to its pin. A line someone holds stays with them. */
    private static void onMounted(Mob animal, Player rider, Entity holder) {
        if (holder instanceof PicketPinEntity pin && pin.holds(animal)) {
            free(animal);
            pin.handOver(rider);
            return;
        }
        if (holder instanceof Player player) {
            untie(player, animal);
        }
        free(animal);
    }

    /** Getting off by crouching ties the animal to a spare line in the hotbar or off hand. */
    public static void onDismount(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityMounting() instanceof ServerPlayer player) || !(event.getEntityBeingMounted() instanceof Mob animal)
                || !Feature.PICKET_LINE.isEnabled() || !player.isShiftKeyDown() || !player.isAlive() || player.isSpectator() || player.hasDisconnected()
                || !animal.isAlive() || !animal.canHaveALeashAttachedToIt()
                || animal.getPassengers().stream().anyMatch(other -> other != player && other instanceof Player)) {
            return;
        }
        ItemStack line = spareLine(player);
        if (line != null) {
            tie(line, animal, player);
            hold(line, player);
            animal.playSound(SoundEvents.LEASH_KNOT_PLACE);
        }
    }

    /** Selects the line's hotbar slot, ready to pin the animal down. One in the off hand is held already. */
    private static void hold(ItemStack line, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (inventory.getItem(slot) == line && slot != inventory.selected) {
                inventory.selected = slot;
                player.connection.send(new ClientboundSetCarriedItemPacket(slot));
            }
        }
    }

    @Nullable
    private static ItemStack spareLine(Player player) {
        if (isSpare(player.getMainHandItem())) {
            return player.getMainHandItem();
        }
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (isSpare(player.getInventory().getItem(slot))) {
                return player.getInventory().getItem(slot);
            }
        }
        return isSpare(player.getOffhandItem()) ? player.getOffhandItem() : null;
    }

    private static boolean isSpare(ItemStack stack) {
        return stack.is(ModItems.PICKET_LINE.get()) && !stack.has(ModDataComponents.PICKET_TIE.get());
    }

    static void tooFar(Player player) {
        Feedback.actionBar(player, ModLang.PICKET_TOO_FAR);
    }
}
