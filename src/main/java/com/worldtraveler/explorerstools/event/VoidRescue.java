package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.afk.AfkManager;
import com.worldtraveler.explorerstools.compat.sable.ShipArrival;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Brings a player who has ended up below the world back to their spawn point, alive and with everything they carry,
 * along with the animal they are riding. Vanilla only starts to hurt 64 blocks below the world, so someone falling
 * is normally caught before that.
 *
 * <p>The player goes through vanilla's own respawn, the way it brings a living player back from the End. So beds,
 * anchors (no charge used), campfires, Sable ships and other mods' spawn points all follow their usual rules.
 */
public final class VoidRescue {

    /**
     * No second rescue within this many ticks. If the spawn point itself drops the player into the void, the void
     * gets to kill them as usual rather than the two trading the player back and forth forever.
     */
    private static final int COOLDOWN_TICKS = 100;

    /** How far from the player to look for somewhere the animal fits. */
    private static final int MOUNT_SEARCH_RADIUS = 8;
    private static final int MOUNT_SEARCH_HEIGHT = 3;
    /** How far to look when there is nowhere that close. */
    private static final int WIDE_SEARCH_RADIUS = 16;
    private static final double PLAYER_CLEARANCE = 0.2;
    /** How far above the player an animal waits for a ship to load, so as not to push them. */
    private static final double HOLD_HEIGHT = 3;
    private static final int MOUNT_SLOW_FALLING_TICKS = 600;
    /** How long to wait for a ship to load. Sable gives up holding the player after 160 ticks. */
    private static final int BOARDING_TIMEOUT_TICKS = 200;

    private static final Map<UUID, Integer> LAST_RESCUE = new HashMap<>();
    private static final List<Boarding> BOARDING = new ArrayList<>();

    /** Set only while a rescued player's menu is being closed: the player, and what they would have dropped. */
    private static ServerPlayer closing;
    private static List<ItemStack> closingOverflow;

    private VoidRescue() {
    }

    /** Before the levels and players tick, so someone teleported far down is usually caught before the void hurts them. */
    public static void onServerTick(ServerTickEvent.Pre event) {
        if (!BOARDING.isEmpty()) {
            tickBoarding(event.getServer());
        }
        if (!Feature.VOID_RESCUE.isEnabled() || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        MinecraftServer server = event.getServer();
        // A copy: a rescue replaces the player in the list.
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (needsRescue(player)) {
                Integer last = LAST_RESCUE.get(player.getUUID());
                int now = server.getTickCount();
                // now < last: left over from another world in the same single-player session.
                if (last == null || now < last || now - last >= COOLDOWN_TICKS) {
                    LAST_RESCUE.put(player.getUUID(), now);
                    rescue(player);
                }
            }
        }
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_RESCUE.remove(event.getEntity().getUUID());
        // Before the player is saved: whatever was still waiting for their ship is dealt with now.
        for (Boarding boarding : List.copyOf(BOARDING)) {
            if (boarding.player.equals(event.getEntity().getUUID()) && event.getEntity() instanceof ServerPlayer player) {
                BOARDING.remove(boarding);
                board(boarding, player, boarding.findMount());
            }
        }
    }

    private static boolean needsRescue(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        return player.getY() <= level.getMinBuildHeight() - ServerConfig.VOID_RESCUE_BLOCKS_BELOW.get()
                && player.isAlive() && !player.isRemoved() && !player.isChangingDimension()
                && player.gameMode.isSurvival()
                && ServerConfig.VOID_RESCUE_LIST_MODE.get()
                        .allows(ServerConfig.VOID_RESCUE_DIMENSIONS.get(), level.dimension().location());
    }

    private static void rescue(ServerPlayer player) {
        // Only the rider in front brings the animal: a camel's second rider goes to their own spawn point.
        Mob mount = player.getVehicle() instanceof Mob mob && mob.getFirstPassenger() == player ? mob : null;

        AfkManager.exit(player, true);
        List<ItemStack> overflow = closeMenu(player);
        player.stopRiding();

        // As ServerGamePacketListenerImpl does for a player leaving the End.
        ServerPlayer rescued = player.server.getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        rescued.connection.player = rescued;
        rescued.connection.resetPosition();
        // In chat, since the action bar may be saying that the campfire spawn point was lost.
        rescued.displayClientMessage(Component.translatable(ModLang.VOID_RESCUED).withStyle(ChatFormatting.GRAY), false);
        MilestoneTrigger.award(rescued, Milestone.VOID_RESCUE);

        if (mount != null && !mount.isAlive()) {
            mount = null;
        }
        if (mount != null) {
            // Any other rider is rescued on their own account; without this they would be carried along.
            for (Entity passenger : List.copyOf(mount.getPassengers())) {
                if (passenger instanceof Player) {
                    passenger.stopRiding();
                }
            }
        }

        ShipArrival ship = CampfireRespawn.SABLE_LOADED ? ShipArrival.of(rescued) : null;
        if (ship == null) {
            giveBack(rescued, overflow);
            if (mount != null) {
                settle(rescued, mount, rescued.serverLevel(), rescued.position());
            }
        } else if (mount != null || !overflow.isEmpty()) {
            // The deck may not be there yet, so the rest follows once it is.
            UUID waiting = null;
            if (mount != null && ship.isLoaded()) {
                boardMount(rescued, ship, mount, rescued.position());
            } else if (mount != null) {
                Entity moved = move(mount, rescued.serverLevel(), rescued.position().add(0, HOLD_HEIGHT, 0));
                waiting = moved != null ? moved.getUUID() : null;
            }
            BOARDING.add(new Boarding(rescued.getUUID(), ship, rescued.position(), waiting, overflow,
                    rescued.server.getTickCount() + BOARDING_TIMEOUT_TICKS));
        }
    }

    // --- Items

    /**
     * Closes the player's menu while they still count as alive, so that what is on the cursor or in a crafting grid goes
     * back into the inventory. Returns what didn't fit, which would otherwise be dropped into the void.
     */
    private static List<ItemStack> closeMenu(ServerPlayer player) {
        List<ItemStack> overflow = new ArrayList<>();
        closing = player;
        closingOverflow = overflow;
        try {
            player.closeContainer();
        } finally {
            closing = null;
            closingOverflow = null;
        }
        return overflow;
    }

    /** Last in line, so other mods have had their say about the drop. */
    public static void onItemToss(ItemTossEvent event) {
        if (closing != null && event.getPlayer() == closing) {
            closingOverflow.add(event.getEntity().getItem().copy());
            event.setCanceled(true);
        }
    }

    /** Into the inventory if there is room after all, else at the player's feet (not thrown: it could go overboard). */
    private static void giveBack(ServerPlayer player, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (player.isAlive()) {
                player.getInventory().add(stack);
            }
            if (!stack.isEmpty()) {
                player.serverLevel().addFreshEntity(
                        new ItemEntity(player.serverLevel(), player.getX(), player.getY(), player.getZ(), stack, 0, 0, 0));
            }
        }
    }

    // --- Ships

    /**
     * An animal and leftover items on their way to a ship that may still be loading. The animal is kept above
     * {@code arrival}, where the player is held, until then.
     */
    private record Boarding(UUID player, ShipArrival ship, Vec3 arrival, UUID mount, List<ItemStack> items, int deadline) {

        Mob findMount() {
            return mount != null && ship.level().getEntity(mount) instanceof Mob mob && mob.isAlive() ? mob : null;
        }
    }

    private static void tickBoarding(MinecraftServer server) {
        // A copy: moving an animal fires events that could lead back here.
        for (Boarding boarding : List.copyOf(BOARDING)) {
            ServerPlayer player = server.getPlayerList().getPlayer(boarding.player);
            boolean late = server.getTickCount() >= boarding.deadline;
            if (player == null) {
                BOARDING.remove(boarding);
                continue;
            }
            Mob mount = boarding.findMount();
            boolean aboard = !ShipArrival.isHeld(player) && boarding.ship.isLoaded()
                    && (mount != null || boarding.mount == null);
            if (aboard || late) {
                BOARDING.remove(boarding);
                board(boarding, player, mount);
            } else if (mount != null) {
                mount.teleportTo(boarding.arrival.x, boarding.arrival.y + HOLD_HEIGHT, boarding.arrival.z);
                mount.setDeltaMovement(Vec3.ZERO);
                mount.resetFallDistance();
            }
        }
    }

    private static void board(Boarding boarding, ServerPlayer player, Mob mount) {
        giveBack(player, boarding.items);
        if (mount != null) {
            boardMount(player, boarding.ship, mount, boarding.arrival);
        }
    }

    /** Puts the animal on the deck, or on the ground near {@code arrival} if there is no room or no ship. */
    private static void boardMount(ServerPlayer player, ShipArrival ship, Mob mount, Vec3 arrival) {
        Vec3 deck = ship.findSpot(mount.getType(), MOUNT_SEARCH_RADIUS, MOUNT_SEARCH_HEIGHT);
        if (deck == null) {
            deck = ship.findSpot(mount.getType(), WIDE_SEARCH_RADIUS, WIDE_SEARCH_RADIUS);
        }
        if (deck == null) {
            settle(player, mount, ship.level(), arrival);
            return;
        }
        Entity moved = move(mount, ship.level(), deck);
        if (moved != null) {
            ship.ride(moved);
        }
    }

    // --- The animal

    private static Entity move(Mob mount, ServerLevel level, Vec3 to) {
        Entity moved = mount.changeDimension(new DimensionTransition(level, to, Vec3.ZERO, mount.getYRot(), mount.getXRot(),
                DimensionTransition.PLACE_PORTAL_TICKET));
        if (moved != null) {
            moved.resetFallDistance();
        }
        return moved;
    }

    /**
     * Puts the animal somewhere it fits, as near to {@code near} as can be, and never inside blocks. If that isn't
     * beside the player, they are told where it is.
     */
    private static void settle(ServerPlayer player, Mob mount, ServerLevel level, Vec3 near) {
        EntityType<?> type = mount.getType();
        BlockPos around = BlockPos.containing(near);
        Vec3 floor = nearestFloor(type, level, near, MOUNT_SEARCH_RADIUS, MOUNT_SEARCH_HEIGHT);
        if (floor != null) {
            move(mount, level, floor);
            return;
        }
        // Under a bedrock roof the "surface" is the top of the roof, so look further around instead.
        floor = level.dimensionType().hasCeiling()
                ? nearestFloor(type, level, near, WIDE_SEARCH_RADIUS, WIDE_SEARCH_RADIUS)
                : surfaceFloor(type, level, around);
        if (floor != null) {
            tellWhere(player, move(mount, level, floor), floor);
            return;
        }
        if (level.noCollision(type.getDimensions().makeBoundingBox(near))) {
            Entity moved = move(mount, level, near);
            floatDown(moved);
            // High over water, say, when there is no room on a ship's deck: it ends up down there, away from the player.
            int landing = surfaceY(level, around);
            if (near.y - landing > MOUNT_SEARCH_HEIGHT) {
                tellWhere(player, moved, new Vec3(near.x, landing, near.z));
            }
            return;
        }
        ServerLevel overworld = level.getServer().overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        floor = surfaceFloor(type, overworld, spawn);
        if (floor != null) {
            tellWhere(player, move(mount, overworld, floor), floor);
        } else {
            // Open water, say.
            Vec3 top = Vec3.atBottomCenterOf(spawn.atY(Math.max(surfaceY(overworld, spawn), spawn.getY())));
            Entity moved = move(mount, overworld, top);
            floatDown(moved);
            tellWhere(player, moved, top);
        }
    }

    /** Tells the player where their animal went. In chat, so that the coordinates can be scrolled back to. */
    private static void tellWhere(ServerPlayer player, Entity mount, Vec3 at) {
        if (mount == null) {
            return; // another mod stopped the move
        }
        BlockPos pos = BlockPos.containing(at);
        Component message = mount.hasCustomName()
                ? Component.translatable(ModLang.VOID_RESCUE_MOUNT_NAMED, mount.getCustomName(), pos.getX(), pos.getY(), pos.getZ())
                : Component.translatable(ModLang.VOID_RESCUE_MOUNT_UNNAMED, mount.getType().getDescription(), pos.getX(), pos.getY(), pos.getZ());
        // World spawn, when the player woke in another dimension: the coordinates alone would mislead.
        if (mount.level().dimension() == Level.OVERWORLD && player.level().dimension() != Level.OVERWORLD) {
            message = Component.translatable(ModLang.VOID_RESCUE_MOUNT_IN_OVERWORLD, message);
        }
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.GRAY), false);
    }

    private static void floatDown(Entity mount) {
        if (mount instanceof Mob mob) {
            mob.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, MOUNT_SLOW_FALLING_TICKS));
        }
    }

    /** The nearest safe floor with room for the animal, or null. The player's own spot is often too tight for a horse. */
    private static Vec3 nearestFloor(EntityType<?> type, ServerLevel level, Vec3 player, int radius, int height) {
        for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(player), radius, height, radius)) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(type, level, pos, true);
            if (spot != null && isClearOfPlayer(type, spot, player)) {
                return spot;
            }
        }
        return null;
    }

    /**
     * Whether an animal at {@code spot} stands clear of the player at {@code player}. Overlapping, it would push them
     * away, and a player who wakes beside a campfire would go into the fire.
     */
    public static boolean isClearOfPlayer(EntityType<?> type, Vec3 spot, Vec3 player) {
        return !type.getDimensions().makeBoundingBox(spot)
                .intersects(EntityType.PLAYER.getDimensions().makeBoundingBox(player).inflate(PLAYER_CLEARANCE));
    }

    /** The nearest safe floor under the open sky, or null. */
    private static Vec3 surfaceFloor(EntityType<?> type, ServerLevel level, BlockPos around) {
        for (BlockPos column : BlockPos.withinManhattan(around, WIDE_SEARCH_RADIUS, 0, WIDE_SEARCH_RADIUS)) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(type, level, column.atY(surfaceY(level, column)), true);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    private static int surfaceY(ServerLevel level, BlockPos column) {
        // Asked of the chunk, as the level answers with the bottom of the world for a chunk that isn't loaded.
        return level.getChunk(column).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX() & 15, column.getZ() & 15) + 1;
    }
}
