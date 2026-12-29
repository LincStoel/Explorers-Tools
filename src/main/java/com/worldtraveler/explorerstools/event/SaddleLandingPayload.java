package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.client.SaddleBounce;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells a player they have just fallen into the saddle, from {@code height} blocks above it. */
public record SaddleLandingPayload(float height) implements CustomPacketPayload {

    public static final Type<SaddleLandingPayload> TYPE = new Type<>(ExplorersTools.id("saddle_landing"));
    public static final StreamCodec<ByteBuf, SaddleLandingPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, SaddleLandingPayload::height, SaddleLandingPayload::new);

    public static void handle(SaddleLandingPayload payload, IPayloadContext context) {
        SaddleBounce.start(context.player(), payload.height);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
