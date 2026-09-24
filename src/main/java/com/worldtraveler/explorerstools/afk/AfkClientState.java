package com.worldtraveler.explorerstools.afk;

import com.worldtraveler.explorerstools.ModLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The client's view of who is AFK, filled by {@link AfkPayload}. Deliberately free of
 * client-only classes: the payload handler that feeds it is registered on both sides.
 */
public final class AfkClientState {

    private static final Set<Integer> AFK_ENTITY_IDS = ConcurrentHashMap.newKeySet();

    private AfkClientState() {
    }

    public static boolean isAfk(Player player) {
        return AFK_ENTITY_IDS.contains(player.getId());
    }

    public static void clear() {
        AFK_ENTITY_IDS.clear();
    }

    private static long lastBlockedMessage = -1000;

    /** "You are AFK. Run /afk to return." for an action the client cancelled itself, at most once a second. */
    public static void notifyBlocked(Player player) {
        long now = player.level().getGameTime();
        if (now - lastBlockedMessage >= 20) {
            lastBlockedMessage = now;
            player.displayClientMessage(Component.translatable(ModLang.AFK_BLOCKED).withStyle(ChatFormatting.GRAY), true);
        }
    }

    public static void handle(AfkPayload payload, IPayloadContext context) {
        if (payload.afk()) {
            AFK_ENTITY_IDS.add(payload.entityId());
        } else {
            AFK_ENTITY_IDS.remove(payload.entityId());
        }
        // Re-run the name-format event so the [afk] prefix appears on (or leaves) the name tag.
        Entity entity = context.player().level().getEntity(payload.entityId());
        if (entity instanceof Player player) {
            player.refreshDisplayName();
        }
    }
}
