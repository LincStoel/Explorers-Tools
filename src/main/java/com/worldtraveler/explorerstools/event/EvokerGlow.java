package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** When an evoker summons vexes it lights up, so the player can find the caster instead of fighting the swarm. */
public final class EvokerGlow {

    private EvokerGlow() {
    }

    /**
     * Only a freshly created vex counts: not one reloaded with its chunk. Vanilla's summon
     * goal sets the owner before adding the vex, so the owner is known here.
     */
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof Vex vex)
                || !Feature.EVOKER_GLOW.isEnabled()) {
            return;
        }
        Mob owner = vex.getOwner();
        if (owner instanceof Evoker evoker) {
            glow(evoker);
        } else if (owner == null) {
            double radius = ServerConfig.EVOKER_GLOW_RADIUS.get();
            for (Evoker evoker : event.getLevel().getEntitiesOfClass(Evoker.class, vex.getBoundingBox().inflate(radius))) {
                glow(evoker);
            }
        }
        // Owned by anything else (a player's summon, say): nothing glows.
    }

    /** Ambient, no particles. Applying it again refreshes the timer. */
    private static void glow(Evoker evoker) {
        evoker.addEffect(new MobEffectInstance(MobEffects.GLOWING, ServerConfig.EVOKER_GLOW_TICKS.get(), 0, true, false));
        if (evoker.level() instanceof ServerLevel level) {
            MilestoneTrigger.awardNear(level, evoker.position(), Milestone.EVOKER_GLOW);
        }
    }
}
