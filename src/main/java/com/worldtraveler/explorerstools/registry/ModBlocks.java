package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.altar.ReturnAltarBlock;
import com.worldtraveler.explorerstools.altar.ReturnAltarBlockEntity;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import com.worldtraveler.explorerstools.cairn.CairnBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExplorersTools.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExplorersTools.MOD_ID);

    public static final DeferredBlock<ReturnAltarBlock> RETURN_ALTAR = BLOCKS.registerBlock("return_altar", ReturnAltarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3.0F, 1200.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).lightLevel(state -> 7).noOcclusion().pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<CairnBlock> CAIRN = BLOCKS.registerBlock("cairn", CairnBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.5F).sound(SoundType.STONE).noOcclusion().dynamicShape()
                    .noLootTable().pushReaction(PushReaction.DESTROY));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReturnAltarBlockEntity>> RETURN_ALTAR_ENTITY =
            BLOCK_ENTITIES.register("return_altar", () -> BlockEntityType.Builder.of(ReturnAltarBlockEntity::new, RETURN_ALTAR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CairnBlockEntity>> CAIRN_ENTITY =
            BLOCK_ENTITIES.register("cairn", () -> BlockEntityType.Builder.of(CairnBlockEntity::new, CAIRN.get()).build(null));

    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
