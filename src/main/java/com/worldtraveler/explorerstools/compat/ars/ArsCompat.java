package com.worldtraveler.explorerstools.compat.ars;

import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Entry point for the Ars Nouveau integration. Only called when Ars is loaded, so no Ars
 * class is ever touched without it.
 */
public final class ArsCompat {

    private ArsCompat() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EffectResolveEvent.Pre.class, SpellProtection::onPre);
        NeoForge.EVENT_BUS.addListener(EffectResolveEvent.Post.class, SpellProtection::onPost);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, SpellProtection::onBreak);
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, SpellProtection::onDetonate);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, SpellProtection::onServerTick);
    }
}
