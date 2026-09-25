package com.worldtraveler.explorerstools.afk;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Every event the AFK lock touches. The interaction cancels run on both sides: on
 * the client (from {@link AfkClientState}) so nothing is predicted or sent, and on
 * the server as the authority. They run at HIGHEST so no other handler acts first.
 */
public final class AfkEvents {

    /** Vanilla only spawns mobs within 128 blocks of a player. */
    private static final double SPAWN_RANGE_SQR = 128.0 * 128.0;

    private AfkEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, AfkEvents::onPlayerTick);

        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickItem.class, AfkEvents::blockInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, AfkEvents::blockInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteract.class, AfkEvents::blockInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteractSpecific.class, AfkEvents::blockInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.LeftClickBlock.class, AfkEvents::blockInteraction);
        bus.addListener(EventPriority.HIGHEST, AttackEntityEvent.class, AfkEvents::onAttack);
        bus.addListener(EventPriority.HIGHEST, BlockEvent.BreakEvent.class, AfkEvents::onBreak);
        bus.addListener(EventPriority.HIGHEST, BlockEvent.EntityPlaceEvent.class, AfkEvents::onPlace);
        bus.addListener(EventPriority.HIGHEST, LivingSwapItemsEvent.Hands.class, AfkEvents::onSwapHands);
        bus.addListener(EventPriority.HIGHEST, ItemTossEvent.class, AfkEvents::onToss);
        bus.addListener(EventPriority.HIGHEST, PlayerContainerEvent.Open.class, AfkEvents::onContainerOpen);

        bus.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, AfkEvents::onIncomingDamage);
        bus.addListener(LivingDamageEvent.Post.class, AfkEvents::onDamaged);
        bus.addListener(EventPriority.HIGHEST, LivingChangeTargetEvent.class, AfkEvents::onChangeTarget);
        bus.addListener(MobSpawnEvent.PositionCheck.class, AfkEvents::onSpawnPositionCheck);

        bus.addListener(PlayerEvent.NameFormat.class, AfkEvents::onNameFormat);
        bus.addListener(PlayerEvent.TabListNameFormat.class, AfkEvents::onTabListNameFormat);

        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, AfkEvents::onLoggedIn);
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, AfkEvents::onLoggedOut);
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, AfkEvents::onRespawn);
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, AfkEvents::onChangedDimension);
        bus.addListener(EventPriority.LOWEST, EntityTeleportEvent.TeleportCommand.class, AfkEvents::onTeleportCommand);
    }

    /** AFK as far as this side knows: the attachment on the server, the synced flag for the local player on the client. */
    static boolean isAfk(Player player) {
        if (player.level().isClientSide) {
            return player.isLocalPlayer() && AfkClientState.isAfk(player);
        }
        return player instanceof ServerPlayer serverPlayer && AfkManager.isAfk(serverPlayer);
    }

    /**
     * Cancels and explains. Most actions are cancelled on the client and never reach the
     * server, so the client shows the message itself; the server covers the rest.
     */
    private static void block(Player player, ICancellableEvent event) {
        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) {
            AfkManager.notifyBlocked(serverPlayer);
        } else if (player.level().isClientSide && player.isLocalPlayer()) {
            AfkClientState.notifyBlocked(player);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AfkManager.tick(player);
        }
    }

    private static void blockInteraction(PlayerInteractEvent event) {
        if (event instanceof ICancellableEvent cancellable && isAfk(event.getEntity())) {
            block(event.getEntity(), cancellable);
            switch (event) {
                case PlayerInteractEvent.RightClickItem e -> e.setCancellationResult(InteractionResult.FAIL);
                case PlayerInteractEvent.EntityInteract e -> e.setCancellationResult(InteractionResult.FAIL);
                case PlayerInteractEvent.EntityInteractSpecific e -> e.setCancellationResult(InteractionResult.FAIL);
                case PlayerInteractEvent.RightClickBlock e -> e.setCancellationResult(InteractionResult.FAIL);
                default -> {
                }
            }
        }
    }

    private static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (isAfk(player)) {
            block(player, event);
        } else if (player instanceof ServerPlayer serverPlayer && serverPlayer.hasData(ModAttachments.AFK)) {
            AfkManager.cancelCountdown(serverPlayer);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (isAfk(event.getPlayer())) {
            block(event.getPlayer(), event);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && isAfk(player)) {
            block(player, event);
        }
    }

    private static void onSwapHands(LivingSwapItemsEvent.Hands event) {
        if (event.getEntity() instanceof Player player && isAfk(player)) {
            block(player, event);
        }
    }

    /** Cancelling alone would delete the item, so it goes back into the inventory first. */
    private static void onToss(ItemTossEvent event) {
        Player player = event.getPlayer();
        if (!isAfk(player)) {
            return;
        }
        ItemStack stack = event.getEntity().getItem().copy();
        if (!player.getInventory().add(stack)) {
            // Only reachable if the inventory filled between the toss and now: better on the ground than deleted.
            return;
        }
        block(player, event);
    }

    /** Backstop for containers opened some other way (the client refuses the screen itself). */
    private static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player && isAfk(player)) {
            player.closeContainer();
            AfkManager.notifyBlocked(player);
        }
    }

    /** No harm while AFK, except what even creative mode can't stop: the void and /kill. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isAfk(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    /** Damage during the countdown cancels it, so /afk is no instant shield; it also delays automatic AFK. */
    private static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AfkManager.onDamaged(player);
        }
    }

    /**
     * No natural spawning where the only players within spawning range are AFK: they'd otherwise be
     * idle mob farms. A spot an active player also covers spawns as normal.
     */
    private static void onSpawnPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !ServerConfig.SPEC.isLoaded() || !ServerConfig.AFK_SUPPRESS_SPAWNS.get()
                || !(event.getLevel().getLevel() instanceof ServerLevel level)) {
            return;
        }
        boolean afkNearby = false;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(event.getX(), event.getY(), event.getZ()) <= SPAWN_RANGE_SQR && !player.isSpectator()) {
                if (!AfkManager.isAfk(player)) {
                    return;
                }
                afkNearby = true;
            }
        }
        if (afkNearby) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && !player.level().isClientSide && isAfk(player)) {
            event.setCanceled(true);
        }
    }

    private static MutableComponent prefix() {
        return Component.translatable(ModLang.AFK_PREFIX).withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
    }

    /** The name tag, and every chat line that uses the display name. */
    private static void onNameFormat(PlayerEvent.NameFormat event) {
        if (isAfkForNames(event.getEntity())) {
            event.setDisplayname(prefix().append(event.getDisplayname()));
        }
    }

    private static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        Player player = event.getEntity();
        if (isAfkForNames(player)) {
            Component base = event.getDisplayName() != null ? event.getDisplayName()
                    : PlayerTeam.formatNameForTeam(player.getTeam(), player.getName());
            event.setDisplayName(prefix().append(base));
        }
    }

    /** Name tags render on every client, so here any player counts, not just the local one. */
    private static boolean isAfkForNames(Player player) {
        if (player.level().isClientSide) {
            return AfkClientState.isAfk(player);
        }
        return player instanceof ServerPlayer serverPlayer && AfkManager.isAfk(serverPlayer);
    }

    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Feature.AFK.isEnabled()) {
            AfkManager.sendAllTo(player);
        }
    }

    /** AFK never survives logging out. Vanilla already announces the logout, so this is silent. */
    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            int id = player.getId();
            boolean wasAfk = AfkManager.isAfk(player);
            AfkManager.exit(player, false);
            if (wasAfk) {
                AfkManager.clearOnClients(id);
            }
        }
    }

    /**
     * A respawned player never carries AFK over (the attachment isn't copied), but the entity id is
     * reused, so every client (the player's own included) is told they're not AFK. This can't happen
     * earlier: during the clone the player is briefly out of the player list and would miss it.
     */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Feature.AFK.isEnabled()) {
            AfkManager.clearOnClients(player.getId());
            player.refreshTabListName();
        }
    }

    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && AfkManager.isAfk(player)) {
            AfkManager.exit(player, true);
        }
    }

    /** An operator's /tp moves the anchor rather than being undone on the next tick. */
    private static void onTeleportCommand(EntityTeleportEvent.TeleportCommand event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AfkManager.moveAnchor(player, new Vec3(event.getTargetX(), event.getTargetY(), event.getTargetZ()));
        }
    }
}
