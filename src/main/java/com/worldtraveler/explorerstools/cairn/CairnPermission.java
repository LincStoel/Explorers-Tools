package com.worldtraveler.explorerstools.cairn;

import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/** Who may shape cairns and change trails, by game mode. Laying and mining stones follow vanilla's own rules. */
public final class CairnPermission {

    private CairnPermission() {
    }

    /** On either side: the server config is synced to clients. Never a spectator, whatever the list says. */
    public static boolean mayChange(Player player) {
        GameType mode = gameMode(player);
        return mode != GameType.SPECTATOR
                && ServerConfig.CAIRN_GAME_MODES.get().stream().anyMatch(name -> mode.getName().equalsIgnoreCase(name.trim()));
    }

    private static GameType gameMode(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            return serverPlayer.gameMode.getGameModeForPlayer();
        }
        if (player.isSpectator()) {
            return GameType.SPECTATOR;
        }
        if (player.isCreative()) {
            return GameType.CREATIVE;
        }
        return player.getAbilities().mayBuild ? GameType.SURVIVAL : GameType.ADVENTURE;
    }
}
