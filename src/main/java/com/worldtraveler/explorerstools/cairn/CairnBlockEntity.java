package com.worldtraveler.explorerstools.cairn;

import com.worldtraveler.explorerstools.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** The one to four stones in a cairn block, bottom first. */
public class CairnBlockEntity extends BlockEntity implements Clearable {

    private static final String STONES = "stones";

    private List<CairnStone> stones = List.of();
    private VoxelShape shape = CairnBlock.ONE_STONE;

    public CairnBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CAIRN_ENTITY.get(), pos, state);
    }

    public List<CairnStone> stones() {
        return stones;
    }

    public VoxelShape shape() {
        return shape;
    }

    public boolean isFull() {
        return stones.size() >= CairnStone.PER_BLOCK;
    }

    void add(CairnStone stone) {
        List<CairnStone> changed = new ArrayList<>(stones);
        changed.add(stone);
        change(changed);
    }

    void replace(int index, CairnStone stone) {
        List<CairnStone> changed = new ArrayList<>(stones);
        changed.set(index, stone);
        change(changed);
    }

    CairnStone removeTop() {
        CairnStone top = stones.getLast();
        change(stones.subList(0, stones.size() - 1));
        return top;
    }

    /** Empties it, for the block to drop what it held. */
    List<CairnStone> takeAll() {
        List<CairnStone> taken = stones;
        stones = List.of();
        return taken;
    }

    /** Before something else takes the block's place: /setblock, /clone, or a Sable ship that has copied it. The stones don't drop. */
    @Override
    public void clearContent() {
        set(List.of());
        setChanged();
    }

    private void change(List<CairnStone> changed) {
        set(changed);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    private void set(List<CairnStone> changed) {
        stones = List.copyOf(changed);
        VoxelShape built = Shapes.empty();
        for (int i = 0; i < stones.size(); i++) {
            built = Shapes.or(built, stones.get(i).shape(i));
        }
        shape = stones.isEmpty() ? CairnBlock.ONE_STONE : built;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CairnStone.CODEC.listOf().encodeStart(NbtOps.INSTANCE, stones).ifSuccess(list -> tag.put(STONES, list));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        set(CairnStone.CODEC.listOf(0, CairnStone.PER_BLOCK).parse(NbtOps.INSTANCE, tag.getList(STONES, CompoundTag.TAG_COMPOUND))
                .result().orElse(List.of()));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
