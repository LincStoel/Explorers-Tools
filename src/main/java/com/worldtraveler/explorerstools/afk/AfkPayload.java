package com.worldtraveler.explorerstools.afk;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: player {@code entityId} entered or left AFK. Sent to everyone,
 * so each client can prefix that player's name tag, and so the AFK player's own
 * client can refuse to open inventories.
 */
public record AfkPayload(int entityId, boolean afk) implements CustomPacketPayload {

    public static final Type<AfkPayload> TYPE = new Type<>(ExplorersTools.id("afk"));
    public static final StreamCodec<ByteBuf, AfkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AfkPayload::entityId,
            ByteBufCodecs.BOOL, AfkPayload::afk,
            AfkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
