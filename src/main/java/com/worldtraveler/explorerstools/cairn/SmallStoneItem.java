package com.worldtraveler.explorerstools.cairn;

import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

import java.util.List;

/** A stone chipped off a block, whose colour it keeps. Laid on the ground it starts a cairn; laid on a cairn it goes on top. */
public class SmallStoneItem extends BlockItem {

    public static final ResourceLocation DEFAULT_SOURCE = ResourceLocation.withDefaultNamespace("cobblestone");

    public SmallStoneItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static ItemStack of(ResourceLocation source) {
        ItemStack stack = new ItemStack(ModItems.SMALL_STONE.get());
        stack.set(ModDataComponents.STONE_SOURCE.get(), source);
        return stack;
    }

    public static ResourceLocation source(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.STONE_SOURCE.get(), DEFAULT_SOURCE);
    }

    static CairnStone stone(ItemStack stack, Direction facing, RandomSource random) {
        return new CairnStone(source(stack), StoneSize.LARGE, facing, random.nextFloat());
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!Feature.CAIRNS.isEnabled()) {
            if (player != null && !level.isClientSide) {
                Feedback.disabled(player);
            }
            return InteractionResult.FAIL;
        }
        BlockPos clicked = context.getClickedPos();
        if (level.getBlockState(clicked).getBlock() instanceof CairnBlock) {
            return stack(context, clicked);
        }
        BlockPos beside = new BlockPlaceContext(context).getClickedPos();
        if (level.getBlockState(beside).getBlock() instanceof CairnBlock) {
            return stack(context, beside);
        }
        return super.useOn(context);
    }

    /** Puts one on top of the cairn {@code pos} is part of. */
    private InteractionResult stack(UseOnContext context, BlockPos pos) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos top = CairnBlock.top(level, pos);
        if (!(level.getBlockEntity(top) instanceof CairnBlockEntity cairn)) {
            return InteractionResult.FAIL;
        }
        if (cairn.isFull()) {
            // The next block up. Placing goes through BlockItem, for its checks, sound and events.
            return place(BlockPlaceContext.at(new BlockPlaceContext(context), top, Direction.UP));
        }
        if (player != null && !player.mayUseItemAt(top, Direction.UP, context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            cairn.add(stone(context.getItemInHand(), context.getHorizontalDirection(), level.getRandom()));
            SoundType sound = level.getBlockState(top).getSoundType(level, top, player);
            level.playSound(null, top, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(BuiltInRegistries.BLOCK.get(source(stack)).getName().withStyle(ChatFormatting.GRAY));
    }
}
