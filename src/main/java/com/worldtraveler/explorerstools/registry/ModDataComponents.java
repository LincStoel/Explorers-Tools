package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.GliderUpgrade;
import com.worldtraveler.explorerstools.picket.PicketTie;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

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

    /** On a picket line that is tied to an animal: which one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PicketTie>> PICKET_TIE =
            COMPONENTS.registerComponentType("picket_tie", builder -> builder.persistent(PicketTie.CODEC).networkSynchronized(PicketTie.STREAM_CODEC));

    /** On a glider that has them: explorerstools:copper_lined, waxed and fireproof. */
    public static final Map<GliderUpgrade, DeferredHolder<DataComponentType<?>, DataComponentType<Unit>>> GLIDER_UPGRADES = new EnumMap<>(GliderUpgrade.class);

    static {
        for (GliderUpgrade upgrade : GliderUpgrade.values()) {
            GLIDER_UPGRADES.put(upgrade, COMPONENTS.registerComponentType(upgrade.id(),
                    builder -> builder.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE))));
        }
    }

    private ModDataComponents() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
