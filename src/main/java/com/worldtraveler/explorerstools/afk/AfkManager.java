package com.worldtraveler.explorerstools.afk;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;

/**
 * Entering, holding and leaving AFK. Everything here runs on the logical server.
 *
 * <p>The lock uses transient attribute modifiers under one fixed id (removed by that
 * id, so leaving is exact and never touches anything the player earned elsewhere),
 * a per-tick position anchor, and the event cancels in {@link AfkEvents}. No potion
 * effects, so milk or {@code /effect clear} can't break it.
 */
public final class AfkManager {

    private static final ResourceLocation LOCK_ID = ExplorersTools.id("afk_lock");

    private static final AttributeModifier ZERO = new AttributeModifier(LOCK_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    /**
     * The lock's modifiers. Movement, jumping and reach are multiplied to zero; the reach
     * attributes sync to the client, so it never even raycasts to a target. Gravity too, so a
     * player who went AFK mid-air hovers instead of fighting the anchor every tick; and
     * creative flight, so hovering there doesn't get them kicked for flying.
     */
    private static final Map<Holder<Attribute>, AttributeModifier> LOCK = Map.of(
            Attributes.MOVEMENT_SPEED, ZERO,
            Attributes.JUMP_STRENGTH, ZERO,
            Attributes.GRAVITY, ZERO,
            Attributes.BLOCK_INTERACTION_RANGE, ZERO,
            Attributes.ENTITY_INTERACTION_RANGE, ZERO,
            Attributes.BLOCK_BREAK_SPEED, ZERO,
            NeoForgeMod.CREATIVE_FLIGHT, new AttributeModifier(LOCK_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));

    private static final double ANCHOR_SLACK_SQR = 0.05 * 0.05;
    private static final double COUNTDOWN_MOVE_LIMIT_SQR = 0.5 * 0.5;
    private static final int BLOCKED_MESSAGE_INTERVAL = 20;
    /** Automatic AFK never starts within this many ticks of taking damage. */
    private static final int AUTO_AFK_DAMAGE_GRACE = 200;

    private AfkManager() {
    }

    public static AfkState state(ServerPlayer player) {
        return player.getData(ModAttachments.AFK);
    }

    public static boolean isAfk(ServerPlayer player) {
        return player.hasData(ModAttachments.AFK) && state(player).afk;
    }

    /** {@code /afk} run by the player: leave at once, cancel a running countdown, or start one. */
    public static void toggleSelf(ServerPlayer player) {
        AfkState state = state(player);
        if (state.afk) {
            exit(player, true);
        } else if (state.isCountingDown()) {
            cancelCountdown(player);
        } else {
            int ticks = ServerConfig.AFK_COUNTDOWN_TICKS.get();
            if (ticks <= 0) {
                enter(player, false);
                return;
            }
            state.countdown = ticks;
            state.countdownStart = player.position();
        }
    }

    /** An operator's {@code /afk <target>}: toggles at once, no countdown. Returns the new state. */
    public static boolean toggleNow(ServerPlayer player) {
        AfkState state = state(player);
        if (state.afk) {
            exit(player, true);
            return false;
        }
        state.countdown = -1;
        enter(player, false);
        return true;
    }

    public static void cancelCountdown(ServerPlayer player) {
        AfkState state = state(player);
        if (state.isCountingDown()) {
            state.countdown = -1;
            Feedback.actionBar(player, ModLang.AFK_CANCELLED);
        }
    }

    static void enter(ServerPlayer player, boolean auto) {
        AfkState state = state(player);
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        player.stopRiding();
        player.stopUsingItem();
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        state.afk = true;
        state.autoEntered = auto;
        state.countdown = -1;
        state.anchor = player.position();
        state.anchorDimension = player.level().dimension();
        FoodData food = player.getFoodData();
        state.foodLevel = food.getFoodLevel();
        state.saturation = food.getSaturationLevel();
        state.exhaustion = food.getExhaustionLevel();
        LOCK.forEach((attribute, modifier) -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.addOrUpdateTransientModifier(modifier);
            }
        });
        player.setDeltaMovement(Vec3.ZERO);
        sync(player, true);
        broadcast(player, auto ? ModLang.AFK_AUTO : ModLang.AFK_NOW);
        if (!auto) {
            MilestoneTrigger.award(player, Milestone.AFK);
        }
    }

    /**
     * Leaves AFK. {@code announce} is false on logout, where vanilla already announces
     * the player leaving.
     */
    public static void exit(ServerPlayer player, boolean announce) {
        if (!player.hasData(ModAttachments.AFK)) {
            return;
        }
        AfkState state = state(player);
        boolean wasAfk = state.afk;
        state.countdown = -1;
        if (!wasAfk) {
            return;
        }
        state.afk = false;
        state.autoEntered = false;
        state.lastActiveTick = player.level().getGameTime();
        for (Holder<Attribute> attribute : LOCK.keySet()) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(LOCK_ID);
            }
        }
        sync(player, false);
        if (announce) {
            broadcast(player, ModLang.AFK_NO_LONGER);
        }
    }

    /** Server tick for one player: tracks activity, runs the countdown, holds the lock, or starts automatic AFK. */
    public static void tick(ServerPlayer player) {
        AfkState state = state(player);
        long now = player.level().getGameTime();
        boolean active = trackActivity(player, state, now);
        if (state.isCountingDown()) {
            tickCountdown(player, state);
        } else if (state.afk) {
            if (state.autoEntered && active) {
                exit(player, true);
            } else {
                hold(player, state);
            }
        } else {
            maybeAutoAfk(player, state, now);
        }
    }

    /**
     * Did the player do anything this tick: move, look around, or any action vanilla counts as
     * one (a click, a swing, chat, a command)? While AFK the anchor moves them, so position is
     * ignored then.
     */
    private static boolean trackActivity(ServerPlayer player, AfkState state, long now) {
        boolean moved = !state.afk && player.position().distanceToSqr(state.lastPos) > 0.0025;
        boolean turned = Math.abs(player.getYRot() - state.lastYaw) > 0.5F || Math.abs(player.getXRot() - state.lastPitch) > 0.5F;
        boolean acted = player.getLastActionTime() != state.lastActionTime;
        state.lastPos = player.position();
        state.lastYaw = player.getYRot();
        state.lastPitch = player.getXRot();
        state.lastActionTime = player.getLastActionTime();
        if (moved || turned || acted) {
            state.lastActiveTick = now;
            return true;
        }
        return false;
    }

    private static void maybeAutoAfk(ServerPlayer player, AfkState state, long now) {
        double minutes = ServerConfig.AFK_AUTO_MINUTES.get();
        if (minutes <= 0 || !Feature.AFK.isEnabled() || player.isSpectator() || !player.isAlive()
                || now - state.lastActiveTick < minutes * 1200 || now - state.lastDamageTick < AUTO_AFK_DAMAGE_GRACE) {
            return;
        }
        enter(player, true);
    }

    /** Taking damage: cancels a countdown, and holds off automatic AFK for a while. */
    static void onDamaged(ServerPlayer player) {
        AfkState state = state(player);
        state.lastDamageTick = player.level().getGameTime();
        cancelCountdown(player);
    }

    /** Whether this player is left out of the sleep count (see SleepStatusMixin). */
    public static boolean absentFromSleep(ServerPlayer player) {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.AFK_EXCLUDE_FROM_SLEEP.get() && isAfk(player);
    }

    private static void tickCountdown(ServerPlayer player, AfkState state) {
        if (player.position().distanceToSqr(state.countdownStart) > COUNTDOWN_MOVE_LIMIT_SQR) {
            cancelCountdown(player);
            return;
        }
        if (state.countdown == 0) {
            enter(player, false);
            return;
        }
        if (state.countdown % 20 == 0) {
            Feedback.actionBar(player, ModLang.AFK_COUNTDOWN, state.countdown / 20);
        }
        state.countdown--;
    }

    private static void hold(ServerPlayer player, AfkState state) {
        if (player.level().dimension() != state.anchorDimension) {
            exit(player, true);
            return;
        }
        // Knockback, pistons, water currents, elytra, creative flight: whatever moved them, put them back.
        if (player.position().distanceToSqr(state.anchor) > ANCHOR_SLACK_SQR) {
            player.teleportTo(state.anchor.x, state.anchor.y, state.anchor.z);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.setTicksFrozen(0);
        FoodData food = player.getFoodData();
        food.setFoodLevel(state.foodLevel);
        food.setSaturation(state.saturation);
        food.setExhaustion(state.exhaustion);
    }

    /** Moves the anchor with an operator's {@code /tp}, so the next tick doesn't undo it. */
    public static void moveAnchor(ServerPlayer player, Vec3 to) {
        if (isAfk(player)) {
            state(player).anchor = to;
        }
    }

    /** "You are AFK. Run /afk to return.", at most once a second. */
    public static void notifyBlocked(ServerPlayer player) {
        AfkState state = state(player);
        long now = player.level().getGameTime();
        if (now - state.lastBlockedMessage >= BLOCKED_MESSAGE_INTERVAL) {
            state.lastBlockedMessage = now;
            Feedback.actionBar(player, ModLang.AFK_BLOCKED);
        }
    }

    /**
     * Tells every client (the player's own included), refreshes the name everywhere it shows, and
     * recounts who needs to sleep.
     */
    private static void sync(ServerPlayer player, boolean afk) {
        PacketDistributor.sendToAllPlayers(new AfkPayload(player.getId(), afk));
        player.refreshDisplayName();
        player.refreshTabListName();
        player.serverLevel().updateSleepingPlayerList();
    }

    /** Sent to a player who just joined, for everyone already AFK. */
    public static void sendAllTo(ServerPlayer joined) {
        for (ServerPlayer other : joined.server.getPlayerList().getPlayers()) {
            if (other != joined && isAfk(other)) {
                PacketDistributor.sendToPlayer(joined, new AfkPayload(other.getId(), true));
            }
        }
    }

    /** Clears a player's AFK flag on every client, without touching the (possibly gone) entity. */
    public static void clearOnClients(int entityId) {
        PacketDistributor.sendToAllPlayers(new AfkPayload(entityId, false));
    }

    private static void broadcast(ServerPlayer player, String key) {
        player.server.getPlayerList().broadcastSystemMessage(
                Component.translatable(key, player.getName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
    }
}
