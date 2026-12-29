package com.worldtraveler.explorerstools.compat.viaromana;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.cairn.CairnBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Via Romana links one block, the bottom of the cairn, and handles attacking that one itself. This makes the rest of a
 * tall cairn do the same: attacking it travels, and crouching mines it.
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class CairnClicks {

    /** Whether the attack key has been down since an earlier attack: then this one goes on with that. */
    private static boolean held;
    /** Whether the press being held was the one that travelled. It mustn't go on to mine the cairn. */
    private static boolean travelled;

    private CairnClicks() {
    }

    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!ViaRomanaCompat.LOADED || !event.isAttack()) {
            return;
        }
        boolean pressed = !held;
        held = true;
        if (pressed) {
            BlockPos cairn = linkedCairn(Minecraft.getInstance());
            travelled = cairn != null;
            if (travelled) {
                CairnLinks.travel(cairn, Screen.hasControlDown());
            }
        }
        if (travelled) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!Minecraft.getInstance().options.keyAttack.isDown()) {
            held = travelled = false;
        }
    }

    /** The linked cairn whose upper part is in the crosshair, or null. */
    private static BlockPos linkedCairn(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null || minecraft.player.isShiftKeyDown()
                || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(minecraft.level.getBlockState(hit.getBlockPos()).getBlock() instanceof CairnBlock)) {
            return null;
        }
        BlockPos bottom = CairnBlock.bottom(minecraft.level, hit.getBlockPos());
        return !bottom.equals(hit.getBlockPos()) && CairnLinks.isLinked(bottom) ? bottom : null;
    }
}
