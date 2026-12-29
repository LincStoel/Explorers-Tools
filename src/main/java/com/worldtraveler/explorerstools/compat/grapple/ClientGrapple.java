package com.worldtraveler.explorerstools.compat.grapple;

import com.yyon.grapplinghook.client.GrappleModClient;
import com.yyon.grapplinghook.client.physics.controller.GrapplingHookPhysicsController;
import com.yyon.grapplinghook.content.physics.PhysicsControllers;
import net.minecraft.world.entity.player.Player;

/** The client's side of a hook, whose physics take over the player's movement. */
public final class ClientGrapple {

    private ClientGrapple() {
    }

    public static boolean isSwinging(Player player) {
        GrapplingHookPhysicsController controller = GrappleModClient.get().getClientControllerManager().getController(player.getId());
        return controller != null && !controller.getType().equals(PhysicsControllers.AIR_FRICTION);
    }

    /** Ends the mod's own flight through the air after letting go, which would fight the glider over the player's speed. */
    public static void endFlight(Player player) {
        GrapplingHookPhysicsController controller = GrappleModClient.get().getClientControllerManager().getController(player.getId());
        if (controller != null && controller.getType().equals(PhysicsControllers.AIR_FRICTION)) {
            controller.disable();
        }
    }
}
