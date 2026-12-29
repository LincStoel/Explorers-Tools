package com.worldtraveler.explorerstools.cairn;

import com.mojang.serialization.MapCodec;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.registry.ModBlocks;
import com.worldtraveler.explorerstools.trail.CairnTrails;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Up to four stones piled in one block. A cairn is a column of these blocks, as tall as you like: stones only ever go on
 * the top of the column, and mining any part of it takes only the topmost stone.
 */
public class CairnBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {

    public static final MapCodec<CairnBlock> CODEC = simpleCodec(CairnBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    static final VoxelShape ONE_STONE = box(2, 0, 2, 14, CairnStone.HEIGHT, 14);

    public CairnBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<CairnBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    // --- The column

    public static BlockPos bottom(LevelReader level, BlockPos pos) {
        BlockPos bottom = pos;
        while (level.getBlockState(bottom.below()).getBlock() instanceof CairnBlock) {
            bottom = bottom.below();
        }
        return bottom;
    }

    public static BlockPos top(LevelReader level, BlockPos pos) {
        BlockPos top = pos;
        while (level.getBlockState(top.above()).getBlock() instanceof CairnBlock) {
            top = top.above();
        }
        return top;
    }

    /** How many stones the whole column holds. */
    public static int height(LevelReader level, BlockPos bottom) {
        int stones = 0;
        for (BlockPos pos = bottom; level.getBlockEntity(pos) instanceof CairnBlockEntity cairn; pos = pos.above()) {
            stones += cairn.stones().size();
        }
        return stones;
    }

    /** Stands a finished cairn on the ground at {@code pos}, in place of whatever is there. */
    public static void build(Level level, BlockPos pos, List<CairnStone> stones) {
        for (int i = 0; i < stones.size(); i += CairnStone.PER_BLOCK) {
            BlockPos at = pos.above(i / CairnStone.PER_BLOCK);
            level.setBlock(at, ModBlocks.CAIRN.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(at) instanceof CairnBlockEntity cairn) {
                stones.subList(i, Math.min(i + CairnStone.PER_BLOCK, stones.size())).forEach(cairn::add);
            }
        }
    }

    // --- Shape and support

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof CairnBlockEntity cairn ? cairn.shape() : ONE_STONE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        if (level.getBlockEntity(below) instanceof CairnBlockEntity cairn) {
            return cairn.isFull();
        }
        return canSupportCenter(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (side == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    // --- Placing and shaping

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CairnBlockEntity cairn && cairn.stones().isEmpty()) {
            float yaw = placer == null ? 0 : placer.getYRot();
            cairn.add(SmallStoneItem.stone(stack, yaw, level.getRandom()));
        }
    }

    /** A pickaxe chips the stone it is used on down a size. A block that small stones are chipped from builds it up one, and isn't used up. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean shrink = stack.is(ItemTags.PICKAXES);
        // With a pickaxe in the main hand, a block in the other doesn't undo its work.
        boolean grow = !shrink && stack.is(ModTags.CAIRN_STONES)
                && (hand == InteractionHand.MAIN_HAND || !player.getMainHandItem().is(ItemTags.PICKAXES));
        if (!shrink && !grow || !(level.getBlockEntity(pos) instanceof CairnBlockEntity cairn) || cairn.stones().isEmpty()
                || !CairnPermission.mayChange(player)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Just under the hit, so that the top face of a stone counts as that stone and not the next one up.
        int index = (int) ((hit.getLocation().y - pos.getY() - 0.001) * CairnStone.PER_BLOCK);
        index = Math.clamp(index, 0, cairn.stones().size() - 1);
        CairnStone stone = cairn.stones().get(index);
        if (grow && !stone.size().canGrow()) {
            // Places the block, as on anything else.
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (shrink && !stone.size().canShrink()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel serverLevel) {
            cairn.replace(index, grow ? stone.grown() : stone.shrunk());
            if (shrink) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }
            level.playSound(null, pos, grow ? SoundEvents.STONE_PLACE : SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1.0F, grow ? 0.8F : 1.3F);
            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5,
                    pos.getY() + (index + 0.5) / CairnStone.PER_BLOCK, pos.getZ() + 0.5, 12, 0.25, 0.1, 0.25, 0.0);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // --- Taking apart

    /**
     * Mining takes the top stone of the column, wherever it was hit. Always false, on both sides: this block isn't what
     * goes, and when it is, it has been removed here already.
     */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (level.isClientSide) {
            return false;
        }
        BlockPos top = top(level, pos);
        if (!(level.getBlockEntity(top) instanceof CairnBlockEntity cairn) || cairn.stones().isEmpty()) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        CairnStone stone = cairn.removeTop();
        if (!player.isCreative()) {
            popResource(level, top, SmallStoneItem.of(stone.source()));
        }
        if (cairn.stones().isEmpty()) {
            level.setBlock(top, level.getFluidState(top).createLegacyBlock(), Block.UPDATE_ALL);
        }
        return false;
    }

    /** Lost any other way (an explosion, a piston, the ground going from under it), it drops every stone it had. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof CairnBlockEntity cairn) {
                for (CairnStone stone : cairn.takeAll()) {
                    popResource(level, pos, SmallStoneItem.of(stone.source()));
                }
            }
            CairnTrails.removed(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof CairnBlockEntity cairn && !cairn.stones().isEmpty()
                ? SmallStoneItem.of(cairn.stones().getLast().source()) : super.getCloneItemStack(level, pos, state);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CairnBlockEntity(pos, state);
    }
}
