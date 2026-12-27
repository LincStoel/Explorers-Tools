package com.worldtraveler.explorerstools.trail;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** The links of one trail near the receiving player. */
public record TrailPayload(String trail, ResourceKey<Level> dimension, List<TrailGraph.Link> links) implements CustomPacketPayload {

    public static final Type<TrailPayload> TYPE = new Type<>(ExplorersTools.id("trail"));
    private static final StreamCodec<ByteBuf, TrailGraph.Link> LINK = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TrailGraph.Link::from, BlockPos.STREAM_CODEC, TrailGraph.Link::to, TrailGraph.Link::new);
    public static final StreamCodec<ByteBuf, TrailPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TrailPayload::trail, ResourceKey.streamCodec(Registries.DIMENSION), TrailPayload::dimension,
            LINK.apply(ByteBufCodecs.list()), TrailPayload::links, TrailPayload::new);

    /** The last one received. Here rather than in a client class, so that registering the handler is safe on a server. */
    private static volatile TrailPayload latest;

    public static TrailPayload latest() {
        return latest;
    }

    public static void clear() {
        latest = null;
    }

    public static void handle(TrailPayload payload, IPayloadContext context) {
        latest = payload;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
