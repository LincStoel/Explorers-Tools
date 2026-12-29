package com.worldtraveler.explorerstools.glider;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * On a player whose glider is open: how the glider looked when it opened, and the game time then. Every client that sees
 * the player gets it, so drawing the glider needs nothing from whichever mod owns the slot it is worn in.
 */
public record Glide(ItemStack glider, long since) {

    public static final StreamCodec<RegistryFriendlyByteBuf, Glide> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Glide::glider, ByteBufCodecs.VAR_LONG, Glide::since, Glide::new);
}
