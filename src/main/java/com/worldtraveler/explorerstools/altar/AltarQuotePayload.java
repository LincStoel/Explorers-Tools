package com.worldtraveler.explorerstools.altar;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the altar at {@code altar} would charge the receiving player. Repeated while they stay near it. */
public record AltarQuotePayload(BlockPos altar, int price) implements CustomPacketPayload {

    public static final Type<AltarQuotePayload> TYPE = new Type<>(ExplorersTools.id("altar_quote"));
    public static final StreamCodec<ByteBuf, AltarQuotePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AltarQuotePayload::altar, ByteBufCodecs.VAR_INT, AltarQuotePayload::price, AltarQuotePayload::new);

    public static void handle(AltarQuotePayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.altar) instanceof ReturnAltarBlockEntity altar) {
            altar.quoted(payload.price);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
