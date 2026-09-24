package com.worldtraveler.explorerstools.compat.ars;

import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Keeps guarded Ars effects (by default Break, Animate Block, Intangible and Pull, when cast on
 * blocks) from removing or moving blocks inside protected structures. Every other spell, and
 * these ones outside those structures, works as normal.
 *
 * <p>How Ars 5.13.1 touches blocks: Break and Intangible loop their area of effect, and Animate
 * Block and Pull go through {@code EnchantedFallingBlock.canFall}; for each block, all of them
 * post a {@link BlockEvent.BreakEvent} (Ars' claim check) from inside their own
 * resolution, between {@link EffectResolveEvent.Pre} and {@link EffectResolveEvent.Post},
 * on the server thread. Cancelling that event skips just that block. The event's player is
 * the real caster when a player casts, so the gate is "a guarded effect is resolving right
 * now", never "the breaker is a fake player".
 *
 * <p>Resolving effects are tracked on a stack, because one effect can resolve another
 * inside itself (Shaper's Focus). {@code Post} is skipped when an effect throws, so the
 * stack is also cleared at the end of every server tick.
 */
final class SpellProtection {

    private static final class Resolving {
        final LivingEntity caster;
        final AbstractEffect effect;
        int protectedBlocks;

        Resolving(LivingEntity caster, AbstractEffect effect) {
            this.caster = caster;
            this.effect = effect;
        }
    }

    private static final ThreadLocal<Deque<Resolving>> RESOLVING = ThreadLocal.withInitial(ArrayDeque::new);

    private SpellProtection() {
    }

    /** Runs last among listeners, and skips cancelled events, so nothing can cancel after it pushes. */
    static void onPre(EffectResolveEvent.Pre event) {
        // Only casts on blocks are guarded: an entity hit (Pull on a mob, say) never touches blocks.
        if (event.world.isClientSide || event.resolveEffect == null || !(event.rayTraceResult instanceof BlockHitResult)
                || !Feature.STRUCTURE_SPELL_PROTECTION.isEnabled()
                || !ProtectionConfig.isProtectedEffect(event.resolveEffect.getRegistryName())) {
            return;
        }
        LivingEntity caster = event.shooter;
        if (ServerConfig.BLOCK_UNDER_MINING_FATIGUE.get() && caster != null && caster.hasEffect(MobEffects.DIG_SLOWDOWN)) {
            event.setCanceled(true);
            if (caster instanceof ServerPlayer player) {
                Feedback.actionBar(player, ModLang.SPELL_FATIGUE);
            }
            return;
        }
        RESOLVING.get().push(new Resolving(caster, event.resolveEffect));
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
            Feedback.actionBar(player, ModLang.SPELL_RESISTED);
        }
    }

    static void onBreak(BlockEvent.BreakEvent event) {
        Resolving top = RESOLVING.get().peek();
        if (top != null && event.getLevel() instanceof ServerLevel level && ProtectionConfig.isProtected(level, event.getPos())) {
            event.setCanceled(true);
            top.protectedBlocks++;
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        RESOLVING.get().clear();
    }
}
