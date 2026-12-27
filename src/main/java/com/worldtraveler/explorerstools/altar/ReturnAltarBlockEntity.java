package com.worldtraveler.explorerstools.altar;

import com.worldtraveler.explorerstools.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tells each player near the altar what a return would cost them, and on the client holds the price this player was
 * told, for the panel above the statue. Each player has their own price, so none of it is saved or shared.
 */
public class ReturnAltarBlockEntity extends BlockEntity {

    private static final double SHOW_RANGE = 6;
    private static final int QUOTE_INTERVAL = 10;
    /** The client stops showing a price it hasn't been told again for this long. */
    private static final int QUOTE_LIFETIME = 25;
    private static final float FADE_PER_TICK = 0.08F;

    private int price;
    private long quotedAt = Long.MIN_VALUE / 2;
    private float fade;
    private float lastFade;

    public ReturnAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.RETURN_ALTAR_ENTITY.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ReturnAltarBlockEntity altar) {
        if ((level.getGameTime() + pos.asLong()) % QUOTE_INTERVAL != 0 || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (ServerPlayer player : serverLevel.players()) {
            if (!player.isSpectator() && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= SHOW_RANGE * SHOW_RANGE) {
                int price = Returns.quote(player, pos);
                if (price > 0) {
                    PacketDistributor.sendToPlayer(player, new AltarQuotePayload(pos, price));
                }
            }
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, ReturnAltarBlockEntity altar) {
        altar.lastFade = altar.fade;
        boolean shown = level.getGameTime() - altar.quotedAt < QUOTE_LIFETIME;
        altar.fade = Mth.clamp(altar.fade + (shown ? FADE_PER_TICK : -FADE_PER_TICK), 0, 1);
    }

    void quoted(int price) {
        this.price = price;
        if (level != null) {
            quotedAt = level.getGameTime();
        }
    }

    public int price() {
        return price;
    }

    public float fade(float partialTick) {
        return Mth.lerp(partialTick, lastFade, fade);
    }
}
