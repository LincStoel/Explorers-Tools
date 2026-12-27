package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.SmallStoneItem;
import com.worldtraveler.explorerstools.registry.ModBlocks;
import com.worldtraveler.explorerstools.registry.ModItems;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.RETURN_ALTAR_ENTITY.get(), ReturnAltarRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.CAIRN_ENTITY.get(), CairnRenderer::new);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> StoneTints.of(SmallStoneItem.source(stack)), ModItems.SMALL_STONE.get());
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> StoneTints.clear());
    }
}
