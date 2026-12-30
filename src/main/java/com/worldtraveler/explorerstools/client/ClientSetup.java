package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.SmallStoneItem;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.punchy.PunchyHands;
import com.worldtraveler.explorerstools.compat.punchy.PunchyMovesPose;
import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import com.worldtraveler.explorerstools.registry.ModBlocks;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModEntities;
import com.worldtraveler.explorerstools.registry.ModItems;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.RETURN_ALTAR_ENTITY.get(), ReturnAltarRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.CAIRN_ENTITY.get(), CairnRenderer::new);
        event.registerEntityRenderer(ModEntities.PICKET_PIN.get(), PicketPinRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PicketPinRenderer.LAYER, PicketPinRenderer::createLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new GliderLayer(renderer));
            }
        }
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (GliderUpgrade upgrade : GliderUpgrade.values()) {
                ItemProperties.register(ModItems.GLIDER.get(), ExplorersTools.id(upgrade.id()),
                        (stack, level, entity, seed) -> upgrade.isOn(stack) ? 1 : 0);
            }
            ItemProperties.register(ModItems.PICKET_LINE.get(), ExplorersTools.id("in_use"),
                    (stack, level, entity, seed) -> stack.has(ModDataComponents.PICKET_TIE.get()) ? 1 : 0);
            if (LoadedMods.PUNCHY) {
                PunchyHands.init();
            }
            if (LoadedMods.PUNCHY_MOVES) {
                PunchyMovesPose.init();
            }
        });
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(GliderClient.CAMERA_KEY);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> StoneTints.of(SmallStoneItem.source(stack)), ModItems.SMALL_STONE.get());
        event.register((stack, layer) -> layer == 0 ? GliderItem.color(stack) : layer == 1 ? GliderItem.tipColor(stack) : -1, ModItems.GLIDER.get());
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> StoneTints.clear());
    }
}
