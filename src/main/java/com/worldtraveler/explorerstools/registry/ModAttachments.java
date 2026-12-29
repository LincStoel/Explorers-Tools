package com.worldtraveler.explorerstools.registry;

import com.mojang.serialization.Codec;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.afk.AfkState;
import com.worldtraveler.explorerstools.altar.DeathRecord;
import com.worldtraveler.explorerstools.glider.Glide;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;

public final class ModAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ExplorersTools.MOD_ID);

    /** A player's AFK state. No serializer, so it never reaches disk: AFK always ends with the session. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AfkState>> AFK =
            ATTACHMENTS.register("afk", () -> AttachmentType.builder(AfkState::new).build());

    /** Set once a wandering trader has refused an emerald block; saved with the trader. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> TRADER_REFUSED =
            ATTACHMENTS.register("trader_refused", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /**
     * Where the player last set their spawn point at a campfire, kept through death and saved. Once the campfire is
     * broken, nothing else tells that the spawn point there was a campfire's: this is how the player is told it went,
     * and how a broken or unloaded campfire on a Sable ship is told from Sable's own spawn points.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GlobalPos>> CAMPFIRE_SPAWN =
            ATTACHMENTS.register("campfire_spawn", () -> AttachmentType.builder(() -> GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO))
                    .serialize(GlobalPos.CODEC).copyOnDeath().build());

    /** Where the player last died, until a Return Altar takes them back there; see {@link DeathRecord}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<DeathRecord>> LAST_DEATH =
            ATTACHMENTS.register("last_death", () -> AttachmentType.builder(() -> new DeathRecord(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO), Optional.empty()))
                    .serialize(DeathRecord.CODEC).copyOnDeath().build());

    /** The last safe ground the player stood on. Not saved: it only matters if they die soon after. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GlobalPos>> LAST_FOOTING =
            ATTACHMENTS.register("last_footing", () -> AttachmentType.builder(() -> GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO)).build());

    /** On a player for as long as their glider is open, for everyone who sees them. Not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Glide>> GLIDE =
            ATTACHMENTS.register("glide", () -> AttachmentType.builder(() -> new Glide(ItemStack.EMPTY, 0)).sync(Glide.STREAM_CODEC).build());

    /** The server's running count of a player's gliding. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Gliders.Log>> GLIDER_LOG =
            ATTACHMENTS.register("glider_log", () -> AttachmentType.builder(Gliders.Log::new).build());

    /** On an animal tied by a picket line rather than a lead, and saved with it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> PICKETED =
            ATTACHMENTS.register("picketed", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
