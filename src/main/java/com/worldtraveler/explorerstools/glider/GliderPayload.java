package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A player asks to open their glider, or to fold it. */
public record GliderPayload(boolean open) implements CustomPacketPayload {

    public static final Type<GliderPayload> TYPE = new Type<>(ExplorersTools.id("glider"));
    public static final StreamCodec<ByteBuf, GliderPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, GliderPayload::open, GliderPayload::new);

    public static void handle(GliderPayload payload, IPayloadContext context) {
        Gliders.onRequest((ServerPlayer) context.player(), payload.open);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
