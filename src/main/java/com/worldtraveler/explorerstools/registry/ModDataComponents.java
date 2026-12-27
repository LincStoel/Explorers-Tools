package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExplorersTools.MOD_ID);

    /** The nether portal a Crying Portal Rod returns to: the lowest portal block of the column it was bound on. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> BOUND_PORTAL =
            COMPONENTS.registerComponentType("bound_portal",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    /** On a compass pointed by an attunement: which one. Enables the distance tooltip. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> ATTUNED =
            COMPONENTS.registerComponentType("attuned",
                    builder -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** On a small stone: the block it was chipped from, which colours it. An id, so a removed mod's stones still load. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> STONE_SOURCE =
            COMPONENTS.registerComponentType("stone_source",
                    builder -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    private ModDataComponents() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
