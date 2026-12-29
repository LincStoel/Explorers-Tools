package com.worldtraveler.explorerstools.testkit.picket;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.worldtraveler.explorerstools.picket.PicketPinEntity;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.testkit.TestCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** {@code /ettest picket <player>}: tagged animals and what holds them, pins, lines and leads carried, and items on the ground, within 24 blocks. */
public final class PicketTestCommands {

    private PicketTestCommands() {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("picket").then(Commands.argument("player", StringArgumentType.word())
                .executes(ctx -> TestCommands.reply(ctx, describe(TestCommands.player(ctx))))));
    }

    private static JsonObject describe(ServerPlayer player) {
        JsonObject out = new JsonObject();
        JsonObject animals = new JsonObject();
        JsonArray pins = new JsonArray();
        JsonArray ground = new JsonArray();
        for (Entity entity : player.level().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(24))) {
            if (entity instanceof Leashable leashable && !entity.getTags().isEmpty()) {
                Entity holder = leashable.getLeashHolder();
                String by = holder == null ? "none" : holder == player ? "player" : BuiltInRegistries.ENTITY_TYPE.getKey(holder.getType()).getPath();
                animals.addProperty(entity.getTags().iterator().next(), by + (entity.hasData(ModAttachments.PICKETED) ? "+line" : ""));
            } else if (entity instanceof PicketPinEntity pin) {
                pins.add(pin.getX() + " " + pin.getY() + " " + pin.getZ() + " " + pin.face().getName());
            } else if (entity instanceof ItemEntity item) {
                ground.add(name(item.getItem()));
            }
        }
        JsonArray carried = new JsonArray();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && !stack.is(net.minecraft.world.item.Items.DIRT)) {
                carried.add(name(stack));
            }
        }
        out.add("animals", animals);
        out.add("pins", pins);
        out.add("ground", ground);
        out.add("carried", carried);
        out.addProperty("riding", player.isPassenger());
        return out;
    }

    private static String name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + (stack.has(ModDataComponents.PICKET_TIE.get()) ? "+tied" : "");
    }
}
