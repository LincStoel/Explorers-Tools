package com.worldtraveler.explorerstools.config;

import com.worldtraveler.explorerstools.ExplorersTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The server's feature toggles win. They live in the COMMON config (recipe and loot conditions
 * read them while datapacks load, before any server config exists), so each side would otherwise
 * read its own file. While joining, before the world loads, the server sends its values, and the
 * client uses them until it disconnects: its creative tab, JEI and item use then match the server.
 */
public final class FeatureSync {

    /** Feature id to enabled, as the server has it. */
    public record Payload(Map<String, Boolean> enabled) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(ExplorersTools.id("features"));
        public static final StreamCodec<ByteBuf, Payload> STREAM_CODEC = ByteBufCodecs.<ByteBuf, String, Boolean, Map<String, Boolean>>map(
                HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL).map(Payload::new, Payload::enabled);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sends the server's toggles during the configuration phase, then finishes at once. */
    public record Task(ServerConfigurationPacketListener listener) implements ICustomConfigurationTask {
        public static final ConfigurationTask.Type TYPE = new ConfigurationTask.Type(ExplorersTools.id("features"));

        @Override
        public void run(Consumer<CustomPacketPayload> sender) {
            Map<String, Boolean> enabled = new HashMap<>();
            for (Feature feature : Feature.values()) {
                enabled.put(feature.id(), CommonConfig.localValue(feature));
            }
            sender.accept(new Payload(enabled));
            listener.finishCurrentTask(TYPE);
        }

        @Override
        public ConfigurationTask.Type type() {
            return TYPE;
        }
    }

    private FeatureSync() {
    }

    public static void handle(Payload payload, IPayloadContext context) {
        Map<Feature, Boolean> synced = new HashMap<>();
        payload.enabled().forEach((id, enabled) -> Feature.byId(id).ifPresent(feature -> synced.put(feature, enabled)));
        CommonConfig.setSynced(synced);
    }
}
