package com.worldtraveler.explorerstools.testkit.viaromana;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.worldtraveler.explorerstools.testkit.TestCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.rasanovum.viaromana.path.Node;
import net.rasanovum.viaromana.path.NodeType;
import net.rasanovum.viaromana.path.PathNetwork;

import java.util.ArrayList;
import java.util.List;

/** {@code /ettest road <x y z x y z ...>} charts a road through those points, {@code roads} lists the linked blocks, {@code roadsclear} removes all. */
public final class RoadTestCommands {

    private RoadTestCommands() {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("road").then(Commands.argument("points", StringArgumentType.greedyString()).executes(ctx -> {
            String[] numbers = StringArgumentType.getString(ctx, "points").trim().split("\\s+");
            List<Node.NodeData> nodes = new ArrayList<>();
            for (int i = 0; i + 2 < numbers.length; i += 3) {
                nodes.add(new Node.NodeData(new BlockPos(Integer.parseInt(numbers[i]), Integer.parseInt(numbers[i + 1]),
                        Integer.parseInt(numbers[i + 2])), 1, NodeType.TELEPORT));
            }
            PathNetwork.TYPE.server(ctx.getSource().getLevel()).createConnectedPath(nodes, null);
            return TestCommands.reply(ctx, "charted " + nodes.size());
        })));
        root.then(Commands.literal("roads").executes(ctx -> {
            var roads = PathNetwork.TYPE.server(ctx.getSource().getLevel());
            JsonArray links = new JsonArray();
            for (Node node : roads.nodes()) {
                roads.getDestination(node.getPos()).ifPresent(link -> links.add(
                        BlockPos.of(link.signPos()).toShortString() + " " + link.settings().name()));
            }
            JsonObject json = new JsonObject();
            json.addProperty("points", roads.size());
            json.add("links", links);
            return TestCommands.reply(ctx, json.toString());
        }));
        root.then(Commands.literal("roadsclear").executes(ctx -> {
            PathNetwork.TYPE.server(ctx.getSource().getLevel()).clear();
            return TestCommands.reply(ctx, "cleared");
        }));
    }
}
