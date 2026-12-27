package com.worldtraveler.explorerstools.compat.ars;

import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Keeps guarded Ars effects (by default Break, Animate Block, Intangible, Pull and Explosion) from
 * removing or moving blocks inside protected structures. Everything else those spells do (Pull on
 * a mob, an explosion's damage) still happens, and every other spell works as normal.
 *
 * <p>How Ars 5.13.1 touches blocks: Break and Intangible loop their area of effect, and Animate
 * Block and Pull go through {@code EnchantedFallingBlock.canFall}; for each block, all of them post
 * a {@link BlockEvent.BreakEvent} (Ars' claim check). Explosion builds an {@code ANExplosion} whose
 * {@code explode()} posts {@link ExplosionEvent.Detonate} with the blocks it will destroy. All of
 * this happens inside the effect's own resolution, between {@link EffectResolveEvent.Pre} and
 * {@link EffectResolveEvent.Post}, on the server thread. The block events' player is the real
 * caster when a player casts, so the gate is "a guarded effect is resolving right now", never "the
 * breaker is a fake player".
 *
 * <p>Resolving effects are tracked on a stack, because one effect can resolve another inside itself
 * (Shaper's Focus). {@code Post} is skipped when an effect throws, so the stack is also cleared at
 * the end of every server tick.
 */
final class SpellProtection {

    private static final class Resolving {
        final LivingEntity caster;
        final AbstractEffect effect;
        /** Mining Fatigue mode: this cast may not touch blocks anywhere. */
        final boolean everywhere;
        int protectedBlocks;

        Resolving(LivingEntity caster, AbstractEffect effect, boolean everywhere) {
            this.caster = caster;
            this.effect = effect;
            this.everywhere = everywhere;
        }

        boolean guards(ServerLevel level, BlockPos pos) {
            return everywhere || ProtectionConfig.isProtected(level, pos);
        }
    }

    private static final ThreadLocal<Deque<Resolving>> RESOLVING = ThreadLocal.withInitial(ArrayDeque::new);

    private SpellProtection() {
    }

    /** Runs last among listeners, and skips cancelled events, so nothing can cancel after it pushes. */
    static void onPre(EffectResolveEvent.Pre event) {
        if (event.world.isClientSide || event.resolveEffect == null || !Feature.STRUCTURE_SPELL_PROTECTION.isEnabled()
                || !ProtectionConfig.isProtectedEffect(event.resolveEffect.getRegistryName())) {
            return;
        }
        LivingEntity caster = event.shooter;
        boolean fatigued = ServerConfig.BLOCK_UNDER_MINING_FATIGUE.get() && caster != null && caster.hasEffect(MobEffects.DIG_SLOWDOWN);
        RESOLVING.get().push(new Resolving(caster, event.resolveEffect, fatigued));
    }

    static void onPost(EffectResolveEvent.Post event) {
        if (event.world.isClientSide || event.resolveEffect == null) {
            return;
        }
        Deque<Resolving> stack = RESOLVING.get();
        Resolving top = stack.peek();
        if (top == null || top.effect != event.resolveEffect) {
            return;
        }
        stack.pop();
        if (top.protectedBlocks > 0 && top.caster instanceof ServerPlayer player) {
            Feedback.actionBar(player, top.everywhere ? ModLang.SPELL_FATIGUE : ModLang.SPELL_RESISTED);
            if (!top.everywhere) {
                MilestoneTrigger.award(player, Milestone.SPELL_RESISTED);
            }
        }
    }

    static void onBreak(BlockEvent.BreakEvent event) {
        Resolving top = RESOLVING.get().peek();
        if (top != null && event.getLevel() instanceof ServerLevel level && top.guards(level, event.getPos())) {
            event.setCanceled(true);
            top.protectedBlocks++;
        }
    }

    /** An Explosion glyph: the protected blocks drop out of the blast; its damage and knockback stay. */
    static void onDetonate(ExplosionEvent.Detonate event) {
        Resolving top = RESOLVING.get().peek();
        if (top != null && event.getLevel() instanceof ServerLevel level) {
            int before = event.getAffectedBlocks().size();
            event.getAffectedBlocks().removeIf(pos -> top.guards(level, pos));
            top.protectedBlocks += before - event.getAffectedBlocks().size();
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        RESOLVING.get().clear();
    }
}
