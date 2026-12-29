package com.worldtraveler.explorerstools;

import com.mojang.logging.LogUtils;
import com.worldtraveler.explorerstools.afk.AfkClientState;
import com.worldtraveler.explorerstools.afk.AfkCommand;
import com.worldtraveler.explorerstools.afk.AfkEvents;
import com.worldtraveler.explorerstools.afk.AfkPayload;
import com.worldtraveler.explorerstools.altar.AltarQuotePayload;
import com.worldtraveler.explorerstools.altar.Returns;
import com.worldtraveler.explorerstools.compat.ars.ArsCompat;
import com.worldtraveler.explorerstools.compat.ars.ProtectionConfig;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.grapple.GrappleHooks;
import com.worldtraveler.explorerstools.compat.roadweaver.CrossingCairns;
import com.worldtraveler.explorerstools.compat.sable.ShipCampfireRecords;
import com.worldtraveler.explorerstools.compat.slots.AccessoriesSlot;
import com.worldtraveler.explorerstools.compat.slots.CuriosSlot;
import com.worldtraveler.explorerstools.compat.viaromana.CairnDestinations;
import com.worldtraveler.explorerstools.compat.viaromana.CairnLinkPayload;
import com.worldtraveler.explorerstools.compat.viaromana.ViaRomanaCompat;
import com.worldtraveler.explorerstools.attunement.Attunement;
import com.worldtraveler.explorerstools.attunement.Attunements;
import com.worldtraveler.explorerstools.config.ClientConfig;
import com.worldtraveler.explorerstools.config.CommonConfig;
import com.worldtraveler.explorerstools.config.FeatureSync;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.event.CampfireRespawn;
import com.worldtraveler.explorerstools.event.EvokerGlow;
import com.worldtraveler.explorerstools.event.HorseTrample;
import com.worldtraveler.explorerstools.event.SaddleLandingPayload;
import com.worldtraveler.explorerstools.event.TraderConversion;
import com.worldtraveler.explorerstools.event.VoidRescue;
import com.worldtraveler.explorerstools.glider.GliderAnvil;
import com.worldtraveler.explorerstools.glider.GliderPayload;
import com.worldtraveler.explorerstools.glider.Gliders;
import com.worldtraveler.explorerstools.item.SurfaceWarperItem;
import com.worldtraveler.explorerstools.picket.PicketLines;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.registry.ModBlocks;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModEntities;
import com.worldtraveler.explorerstools.registry.ModDataMaps;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.registry.ModSerializers;
import com.worldtraveler.explorerstools.registry.ModTriggers;
import com.worldtraveler.explorerstools.trail.TrailCompass;
import com.worldtraveler.explorerstools.trail.TrailPayload;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.slf4j.Logger;

@Mod(ExplorersTools.MOD_ID)
public final class ExplorersTools {

    public static final String MOD_ID = "explorerstools";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public ExplorersTools(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, this::onConfigChanged);
        modBus.addListener(ModConfigEvent.Reloading.class, this::onConfigChanged);

        ModBlocks.register(modBus);
        ModItems.register(modBus);
        ModEntities.register(modBus);
        ModDataComponents.register(modBus);
        ModAttachments.register(modBus);
        ModSerializers.register(modBus);
        ModTriggers.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, this::commonSetup);
        modBus.addListener(RegisterDataMapTypesEvent.class, ModDataMaps::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, this::registerPayloads);
        modBus.addListener(RegisterConfigurationTasksEvent.class, event -> {
            if (event.getListener().hasChannel(FeatureSync.Payload.TYPE)) {
                event.register(new FeatureSync.Task(event.getListener()));
            }
        });
        modBus.addListener(DataPackRegistryEvent.NewRegistry.class,
                event -> event.dataPackRegistry(Attunement.REGISTRY, Attunement.CODEC, Attunement.CODEC));

        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, SurfaceWarperItem::onLivingDamage);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, TraderConversion::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, Attunements::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, EvokerGlow::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, HorseTrample::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, CampfireRespawn::onRespawn);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, VoidRescue::onServerTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, VoidRescue::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ItemTossEvent.class, VoidRescue::onItemToss);
        // Last, so a death another mod prevents isn't remembered.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDeathEvent.class, Returns::onDeath);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, Returns::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, Returns::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, TrailCompass::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, TrailCompass::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, TrailCompass::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, Gliders::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(EntityStruckByLightningEvent.class, Gliders::onStruck);
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, Gliders::onAttack);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickItem.class, Gliders::onUseItem);
        NeoForge.EVENT_BUS.addListener(AnvilUpdateEvent.class, GliderAnvil::onAnvilUpdate);
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, PicketLines::onEntityTick);
        // Last, so an animal the player ends up staying on isn't tied.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityMountEvent.class, PicketLines::onDismount);
        // Sable's classes stay behind this check, so the mod loads cleanly without Sable.
        if (CampfireRespawn.SABLE_LOADED) {
            NeoForge.EVENT_BUS.addListener(LevelEvent.Load.class, ShipCampfireRecords::onLevelLoad);
        }
        AfkEvents.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, this::registerCommands);

        // Every Ars class stays behind this check, so the mod loads cleanly without Ars.
        if (ARS_LOADED) {
            ArsCompat.init();
        }
        // The same goes for RoadWeaver's.
        if (ModList.get().isLoaded("roadweaver")) {
            CrossingCairns.init();
        }
        if (ViaRomanaCompat.LOADED) {
            CairnDestinations.init();
        }
        if (LoadedMods.GRAPPLE) {
            GrappleHooks.init();
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CauldronInteraction.WATER.map().put(ModItems.GLIDER.get(), CauldronInteraction.DYED_ITEM);
            // With both, Accessories' slot is the one there is.
            if (LoadedMods.ACCESSORIES) {
                AccessoriesSlot.register();
            } else if (LoadedMods.CURIOS) {
                CuriosSlot.register();
            }
        });
    }

    private static final boolean ARS_LOADED = ModList.get().isLoaded("ars_nouveau");

    private void onConfigChanged(ModConfigEvent event) {
        if (ARS_LOADED && event.getConfig().getSpec() == ServerConfig.SPEC) {
            ProtectionConfig.reload();
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        // AfkClientState holds no client-only classes, so registering its handler is safe on a dedicated server.
        var registrar = event.registrar(MOD_ID).versioned("3");
        registrar.playToClient(AfkPayload.TYPE, AfkPayload.STREAM_CODEC, AfkClientState::handle);
        registrar.playToClient(AltarQuotePayload.TYPE, AltarQuotePayload.STREAM_CODEC, AltarQuotePayload::handle);
        registrar.playToClient(SaddleLandingPayload.TYPE, SaddleLandingPayload.STREAM_CODEC, SaddleLandingPayload::handle);
        registrar.playToClient(TrailPayload.TYPE, TrailPayload.STREAM_CODEC, TrailPayload::handle);
        registrar.playToServer(GliderPayload.TYPE, GliderPayload.STREAM_CODEC, GliderPayload::handle);
        registrar.playToClient(CairnLinkPayload.TYPE, CairnLinkPayload.STREAM_CODEC, CairnLinkPayload::handle);
        registrar.configurationToClient(FeatureSync.Payload.TYPE, FeatureSync.Payload.STREAM_CODEC, FeatureSync::handle);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        if (Feature.AFK.isEnabled()) {
            AfkCommand.register(event.getDispatcher());
        }
    }
}
