package com.worldtraveler.explorerstools.util;

import com.worldtraveler.explorerstools.ModLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Shared player feedback: action-bar lines, the fizzle sound and the teleport burst. */
public final class Feedback {

    private Feedback() {
    }

    /** A gray line on the action bar: transient feedback that should not clutter chat. */
    public static void actionBar(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    public static void disabled(Player player) {
        actionBar(player, ModLang.ITEM_DISABLED);
    }

    /** The "that didn't work" sound, heard by everyone nearby. */
    public static void fizzle(Level level, Player player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MOSS_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Enderman teleport sound and 100 end-rod particles at a warp destination. */
    public static void teleportBurst(ServerLevel level, double x, double y, double z) {
        level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 100, 1.0, 1.0, 1.0, 0.25);
    }
}
