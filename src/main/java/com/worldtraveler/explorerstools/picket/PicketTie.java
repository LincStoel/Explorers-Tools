package com.worldtraveler.explorerstools.picket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/** On a picket line in use: the animal at the other end, and its name when it was tied. */
public record PicketTie(UUID animal, Component name) {

    public static final Codec<PicketTie> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("animal").forGetter(PicketTie::animal),
            ComponentSerialization.FLAT_CODEC.fieldOf("name").forGetter(PicketTie::name)).apply(instance, PicketTie::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PicketTie> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, PicketTie::animal, ComponentSerialization.STREAM_CODEC, PicketTie::name, PicketTie::new);
}
