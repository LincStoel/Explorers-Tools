package com.worldtraveler.explorerstools.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.worldtraveler.explorerstools.registry.ModTriggers;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** The {@code explorerstools:milestone} advancement trigger: fires when a player reaches a {@link Milestone}. */
public final class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.Instance> {

    /** How close a player has to be to be credited with something that happened to a mob. */
    private static final double WITNESS_RANGE = 32;

    public record Instance(Optional<ContextAwarePredicate> player, Milestone milestone) implements SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Milestone.CODEC.fieldOf("milestone").forGetter(Instance::milestone)).apply(instance, Instance::new));
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public static void award(ServerPlayer player, Milestone milestone) {
        ModTriggers.MILESTONE.get().trigger(player, instance -> instance.milestone() == milestone);
    }

    /** Credits everyone close enough to have seen it. */
    public static void awardNear(ServerLevel level, Vec3 at, Milestone milestone) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.position().closerThan(at, WITNESS_RANGE)) {
                award(player, milestone);
            }
        }
    }
}
