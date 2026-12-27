package com.worldtraveler.explorerstools.altar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

/**
 * Where a player last died, until they return there or die again. {@code footing} is the last safe ground they stood on
 * in that dimension, for a death in the void, in lava or in mid-air.
 */
public record DeathRecord(GlobalPos at, Optional<BlockPos> footing) {

    public static final Codec<DeathRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("at").forGetter(DeathRecord::at),
            BlockPos.CODEC.optionalFieldOf("footing").forGetter(DeathRecord::footing)).apply(instance, DeathRecord::new));
}
