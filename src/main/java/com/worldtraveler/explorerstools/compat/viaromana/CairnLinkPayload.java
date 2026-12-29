package com.worldtraveler.explorerstools.compat.viaromana;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens Via Romana's link screen for a cairn. {@code trail} is the trail it is on, or "". Only sent with Via Romana loaded. */
public record CairnLinkPayload(BlockPos cairn, String trail) implements CustomPacketPayload {

    public static final Type<CairnLinkPayload> TYPE = new Type<>(ExplorersTools.id("cairn_link"));
    public static final StreamCodec<ByteBuf, CairnLinkPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CairnLinkPayload::cairn, ByteBufCodecs.STRING_UTF8, CairnLinkPayload::trail, CairnLinkPayload::new);

    public static void handle(CairnLinkPayload payload, IPayloadContext context) {
        if (ViaRomanaCompat.LOADED) {
            CairnLinks.edit(context.player(), payload.cairn, payload.trail);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
