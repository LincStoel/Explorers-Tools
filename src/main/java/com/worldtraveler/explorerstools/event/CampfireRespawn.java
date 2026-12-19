package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.compat.sable.ShipCampfires;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A lit campfire (any block in {@code #minecraft:campfires}) as a place to come back to, in the dimensions the server
 * config lists: using one with an empty hand sets the player's respawn point, and they wake beside it (never in it,
 * since it still burns). Put out or broken, it is gone like a broken bed. The block-side hooks are in
 * CampfireRespawnMixins.
 *
 * <p>Both sides read this: the client too must know that the click did something, or it would go on to use the held
 * item. NeoForge sends the server config to a client as it joins, so the client sees the server's dimension list.
 */
public final class CampfireRespawn {

    /** Whether Sable (physics ships) is loaded: a campfire on one of its ships respawns through compat.sable. */
    public static final boolean SABLE_LOADED = ModList.get().isLoaded("sable");

    /** Players whose campfire spawn point was just found out or broken, to be told once they have respawned. */
    private static final Set<UUID> LOST = new HashSet<>();

    private CampfireRespawn() {
    }

    /** Whether this is a lit campfire that the feature makes a respawn point in this level. */
    public static boolean counts(BlockState state, Level level) {
        return state.is(BlockTags.CAMPFIRES) && CampfireBlock.isLitCampfire(state)
                && Feature.CAMPFIRE_RESPAWN.isEnabled() && allowedIn(level);
    }

    /** Whether the config's dimension list holds this level's dimension. False before the config has loaded. */
    public static boolean allowedIn(Level level) {
        if (!ServerConfig.SPEC.isLoaded()) {
            return false;
        }
        ResourceLocation here = level.dimension().location();
        for (String id : ServerConfig.CAMPFIRE_RESPAWN_DIMENSIONS.get()) {
            if (here.equals(ResourceLocation.tryParse(id.trim()))) {
                return true;
            }
        }
        return false;
    }

    /** Sets the player's respawn point at the campfire they used. Call only when {@link #counts} holds. */
    public static InteractionResult use(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            // Not forced: on respawn the campfire is asked again, so one put out since gives no spawn point.
            serverPlayer.setRespawnPosition(level.dimension(), pos, player.getYRot(), false, true);
            serverPlayer.setData(ModAttachments.CAMPFIRE_SPAWN, GlobalPos.of(level.dimension(), pos.immutable()));
            if (SABLE_LOADED && level instanceof ServerLevel serverLevel) {
                ShipCampfires.onSpawnSet(serverLevel, pos.immutable());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Where someone respawning at the campfire wakes: beside it, or nowhere once it is out. */
    public static Optional<ServerPlayer.RespawnPosAngle> respawnAt(EntityType<?> type, LevelReader level, BlockPos pos) {
        // The anchor's search: a safe standing spot on the ring around the block, facing it.
        return RespawnAnchorBlock.findStandUpPosition(type, level, pos)
                .map(standAt -> ServerPlayer.RespawnPosAngle.of(standAt, pos));
    }

    /** Whether the player's spawn point here was set at a campfire (and not at another one since). */
    public static boolean setHere(ServerPlayer player, Level level, BlockPos pos) {
        return player.hasData(ModAttachments.CAMPFIRE_SPAWN)
                && player.getData(ModAttachments.CAMPFIRE_SPAWN).equals(GlobalPos.of(level.dimension(), pos));
    }

    /** Notes that the player's campfire spawn point gave no spawn, so they are told why once they have respawned. */
    public static void markLost(ServerPlayer player) {
        player.removeData(ModAttachments.CAMPFIRE_SPAWN);
        LOST.add(player.getUUID());
    }

    /** After a respawn that fell back to world spawn because the campfire was out or gone: says so. */
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (LOST.remove(event.getEntity().getUUID())) {
            Feedback.actionBar(event.getEntity(), ModLang.CAMPFIRE_SPAWN_LOST);
        }
    }
}
