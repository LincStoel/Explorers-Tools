package com.worldtraveler.explorerstools.registry;

import com.mojang.serialization.MapCodec;
import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.StoneChippingRecipe;
import com.worldtraveler.explorerstools.condition.FeatureEnabledCondition;
import com.worldtraveler.explorerstools.glider.GliderBannerRecipe;
import com.worldtraveler.explorerstools.loot.AddItemLootModifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The recipe/loot condition, the special crafting recipes and the global loot modifier codec. */
public final class ModSerializers {

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ExplorersTools.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExplorersTools.MOD_ID);

    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExplorersTools.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<FeatureEnabledCondition>> FEATURE_ENABLED =
            CONDITIONS.register("feature_enabled", () -> FeatureEnabledCondition.CODEC);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<AddItemLootModifier>> ADD_ITEM =
            LOOT_MODIFIERS.register("add_item", () -> AddItemLootModifier.CODEC);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StoneChippingRecipe>> STONE_CHIPPING =
            RECIPES.register("stone_chipping", () -> new SimpleCraftingRecipeSerializer<>(StoneChippingRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<GliderBannerRecipe>> GLIDER_BANNER =
            RECIPES.register("glider_banner", () -> new SimpleCraftingRecipeSerializer<>(GliderBannerRecipe::new));

    private ModSerializers() {
    }

    public static void register(IEventBus modBus) {
        CONDITIONS.register(modBus);
        RECIPES.register(modBus);
        LOOT_MODIFIERS.register(modBus);
    }
}
