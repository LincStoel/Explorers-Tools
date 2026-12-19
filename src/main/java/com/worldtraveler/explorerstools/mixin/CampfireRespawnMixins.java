package com.worldtraveler.explorerstools.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.worldtraveler.explorerstools.compat.sable.ShipCampfires;
import com.worldtraveler.explorerstools.event.CampfireRespawn;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Every lit campfire in {@code #minecraft:campfires} is a respawn point in the configured dimensions (see
 * {@link CampfireRespawn}). The tag can hold any mod's block of any class, so this works on block states, and only
 * steps in where the block itself did nothing.
 *
 * <p>A campfire spawn point that gives no spawn is reported to the player once they have respawned (CampfireRespawn).
 *
 * <p>With Sable, a campfire on a ship is a spawn point too: Sable takes over the respawn lookup for points on ships
 * (by redirecting the call wrapped here), and {@link ShipCampfires} wraps its answer.
 */
public final class CampfireRespawnMixins {

    private CampfireRespawnMixins() {
    }

    @Mixin(BlockBehaviour.BlockStateBase.class)
    public abstract static class Use {
        @ModifyReturnValue(method = "useWithoutItem", at = @At("RETURN"))
        private InteractionResult explorerstools$setSpawn(InteractionResult result, Level level, Player player,
                BlockHitResult hit) {
            BlockState state = (BlockState) (Object) this;
            // Empty main hand only: a held item goes on to its own use (a shovel puts the fire out, a bucket pours,
            // a cooking pot is placed on top, food is eaten), and isn't swallowed by a spawn point.
            if (result != InteractionResult.PASS || !player.getMainHandItem().isEmpty()
                    || !CampfireRespawn.counts(state, level)) {
                return result;
            }
            return CampfireRespawn.use(level, hit.getBlockPos(), player);
        }
    }

    @Mixin(ServerPlayer.class)
    public abstract static class Respawn {
        @ModifyReturnValue(method = "findRespawnAndUseSpawnBlock", at = @At("RETURN"))
        private static Optional<ServerPlayer.RespawnPosAngle> explorerstools$wakeAtCampfire(
                Optional<ServerPlayer.RespawnPosAngle> found, ServerLevel level, BlockPos pos, float angle,
                boolean forced, boolean keepInventory) {
            if (found.isPresent() || forced) {
                return found;
            }
            // Asked again on every respawn: a campfire put out, or a dimension taken off the list, gives no spawn.
            return CampfireRespawn.counts(level.getBlockState(pos), level)
                    ? CampfireRespawn.respawnAt(EntityType.PLAYER, level, pos) : found;
        }

        @WrapOperation(method = "findRespawnPositionAndUseSpawnBlock", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnAndUseSpawnBlock(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FZZ)Ljava/util/Optional;"))
        private Optional<ServerPlayer.RespawnPosAngle> explorerstools$campfireSpawn(ServerLevel level, BlockPos pos,
                float angle, boolean forced, boolean keepInventory,
                Operation<Optional<ServerPlayer.RespawnPosAngle>> original) {
            ServerPlayer self = (ServerPlayer) (Object) this;
            // Asked before the lookup, which forgets a campfire spawn point it finds gone.
            boolean campfire = !forced && CampfireRespawn.setHere(self, level, pos);
            Optional<ServerPlayer.RespawnPosAngle> found;
            if (!forced && CampfireRespawn.SABLE_LOADED && ShipCampfires.isShipCampfire(self, level, pos)) {
                found = ShipCampfires.respawn(self, level, pos,
                        () -> original.call(level, pos, angle, forced, keepInventory));
            } else {
                found = original.call(level, pos, angle, forced, keepInventory);
            }
            if (found.isEmpty() && campfire) {
                CampfireRespawn.markLost(self);
            }
            return found;
        }
    }
}
