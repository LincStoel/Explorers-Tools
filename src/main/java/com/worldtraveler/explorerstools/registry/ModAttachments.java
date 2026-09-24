package com.worldtraveler.explorerstools.registry;

import com.mojang.serialization.Codec;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.afk.AfkState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ExplorersTools.MOD_ID);

    /** A player's AFK state. No serializer, so it never reaches disk: AFK always ends with the session. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AfkState>> AFK =
            ATTACHMENTS.register("afk", () -> AttachmentType.builder(AfkState::new).build());

    /** Set once a wandering trader has refused an emerald block; saved with the trader. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> TRADER_REFUSED =
            ATTACHMENTS.register("trader_refused", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
