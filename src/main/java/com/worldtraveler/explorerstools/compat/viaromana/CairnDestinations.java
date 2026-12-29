package com.worldtraveler.explorerstools.compat.viaromana;

import com.google.gson.JsonElement;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModBlocks;
import com.worldtraveler.explorerstools.trail.CairnTrails;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.rasanovum.runeweaver.Runeweaver;
import net.rasanovum.runeweaver.RuneweaverCodecs;
import net.rasanovum.runeweaver.RuneweaverEventBuilder;
import net.rasanovum.runeweaver.enums.ErrorPolicy;
import net.rasanovum.runeweaver.enums.Lifetime;

/**
 * A cairn beside a charted road can be one of its travel points, as signs are: the charting map used on it opens Via
 * Romana's own screen for that. The rest is Via Romana's, through its {@code via_romana:warp_block} tag.
 */
public final class CairnDestinations {

    private static final ResourceLocation CHARTING_MAP = ResourceLocation.fromNamespaceAndPath("via_romana", "charting_map");
    private static final ResourceLocation WARP_BLOCK_TAG = ResourceLocation.fromNamespaceAndPath("via_romana", "tags/block/warp_block");

    private CairnDestinations() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, CairnDestinations::onRightClickBlock);
        addToTag();
    }

    /**
     * Via Romana writes its tag from its config each time datapacks load, over whatever any datapack has in it. So the cairn
     * is added right after, the same way.
     */
    private static void addToTag() {
        Runeweaver.registerEvent(new RuneweaverEventBuilder<JsonElement>()
                .setCodec(RuneweaverCodecs.JSON_ELEMENT)
                .setPriority(Runeweaver.DEFAULT_PRIORITY + 1)
                .setLifetime(Lifetime.PERSISTENT)
                .setErrorPolicy(ErrorPolicy.LOG)
                .setEventName("Explorer's Tools cairns as Via Romana travel points")
                .setResourceId(WARP_BLOCK_TAG)
                .setEvent(context -> {
                    if (Feature.CAIRNS.isEnabled()) {
                        context.getFile().getAsJsonObject().getAsJsonArray("values").add(ModBlocks.CAIRN.getId().toString());
                    }
                }));
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // Crouching keeps the map's own uses within reach.
        if (!Feature.CAIRNS.isEnabled() || event.getEntity().isSpectator() || event.getEntity().isSecondaryUseActive()
                || !BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).equals(CHARTING_MAP)
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CairnBlock)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level) {
            // Always the bottom block: it is the one that lasts as long as the cairn does.
            BlockPos cairn = CairnBlock.bottom(level, event.getPos());
            PacketDistributor.sendToPlayer(player, new CairnLinkPayload(cairn, CairnTrails.of(level).titleAt(cairn).orElse("")));
        }
    }
}
