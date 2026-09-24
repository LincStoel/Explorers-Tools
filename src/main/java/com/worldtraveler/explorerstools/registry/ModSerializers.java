package com.worldtraveler.explorerstools.registry;

import com.mojang.serialization.MapCodec;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.condition.FeatureEnabledCondition;
import com.worldtraveler.explorerstools.loot.AddItemLootModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The recipe/loot condition and the global loot modifier codec. */
public final class ModSerializers {

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ExplorersTools.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExplorersTools.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<FeatureEnabledCondition>> FEATURE_ENABLED =
            CONDITIONS.register("feature_enabled", () -> FeatureEnabledCondition.CODEC);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<AddItemLootModifier>> ADD_ITEM =
            LOOT_MODIFIERS.register("add_item", () -> AddItemLootModifier.CODEC);

    private ModSerializers() {
    }

    public static void register(IEventBus modBus) {
        CONDITIONS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
    }
}
