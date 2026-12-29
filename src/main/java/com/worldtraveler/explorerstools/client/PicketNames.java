package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.picket.PicketLines;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

import java.util.HashSet;
import java.util.Set;

/** While the player leads several animals, those on a picket line show their names, to tell them from those on leads. */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class PicketNames {

    private static Set<Entity> named = Set.of();

    private PicketNames() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null
                || !player.getInventory().hasAnyMatching(stack -> stack.has(ModDataComponents.PICKET_TIE.get()))) {
            named = Set.of();
            return;
        }
        int led = 0;
        Set<Entity> picketed = new HashSet<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Leashable leashable && leashable.getLeashHolder() == player) {
                led++;
                if (player.getInventory().hasAnyMatching(stack -> PicketLines.isTiedTo(stack, entity))) {
                    picketed.add(entity);
                }
            }
        }
        named = led > 1 ? picketed : Set.of();
    }

    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent event) {
        if (isNamed(event.getEntity()) && Minecraft.renderNames()) {
            event.setCanRender(TriState.TRUE);
        }
    }

    public static boolean isNamed(Entity entity) {
        return named.contains(entity);
    }
}
