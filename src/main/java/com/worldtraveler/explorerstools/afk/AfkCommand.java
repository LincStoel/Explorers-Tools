package com.worldtraveler.explorerstools.afk;

import com.mojang.brigadier.CommandDispatcher;
import com.worldtraveler.explorerstools.ModLang;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /afk} toggles the caller, after a countdown. {@code /afk <target>} is for
 * operators and toggles the target at once.
 */
public final class AfkCommand {

    private AfkCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("afk")
                .executes(context -> {
                    AfkManager.toggleSelf(context.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.argument("target", EntityArgument.player())
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> {
                            ServerPlayer target = EntityArgument.getPlayer(context, "target");
                            boolean nowAfk = AfkManager.toggleNow(target);
                            context.getSource().sendSuccess(() -> Component.translatable(
                                    nowAfk ? ModLang.AFK_TOGGLED_ON : ModLang.AFK_TOGGLED_OFF, target.getDisplayName()), true);
                            return 1;
                        })));
    }
}
