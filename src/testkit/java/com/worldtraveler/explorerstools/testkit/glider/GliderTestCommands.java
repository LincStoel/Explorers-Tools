package com.worldtraveler.explorerstools.testkit.glider;

import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.StringReader;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.grapple.GrappleHooks;
import com.worldtraveler.explorerstools.glider.Gliders;
import com.worldtraveler.explorerstools.testkit.TestCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /ettest glider <player>}: the glider worn, and whether it is open. {@code craft <nine items, comma separated, - for none>}
 * and {@code anvil <player> <item>|<count>|<item>|<count>|<name>}: what comes out. {@code hook <player>}: throws or takes back
 * a grappling hook. {@code cable <x y z x y z>}: a zipline cable (the client needs telling too).
 */
public final class GliderTestCommands {

    private GliderTestCommands() {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("glider").then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
            ServerPlayer player = TestCommands.player(ctx);
            ItemStack worn = Gliders.worn(player);
            JsonObject json = new JsonObject();
            json.addProperty("open", Gliders.isGliding(player));
            json.addProperty("worn", describe(ctx, worn));
            json.addProperty("damage", worn.getDamageValue());
            json.addProperty("onChest", !worn.isEmpty() && worn == player.getItemBySlot(EquipmentSlot.CHEST));
            json.addProperty("fallDistance", player.fallDistance);
            json.addProperty("y", player.getY());
            json.addProperty("health", player.getHealth());
            return TestCommands.reply(ctx, json);
        })));
        root.then(Commands.literal("craft").then(Commands.argument("items", StringArgumentType.greedyString()).executes(ctx -> {
            List<ItemStack> items = new ArrayList<>();
            for (String item : StringArgumentType.getString(ctx, "items").split(";")) {
                items.add(item.equals("-") ? ItemStack.EMPTY : parse(ctx, item, 1));
            }
            CraftingInput input = CraftingInput.of(3, 3, items);
            var level = ctx.getSource().getLevel();
            return TestCommands.reply(ctx, level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .map(recipe -> describe(ctx, recipe.value().assemble(input, level.registryAccess()))).orElse("none"));
        })));
        root.then(Commands.literal("anvil").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("what", StringArgumentType.greedyString()).executes(ctx -> {
                    String[] parts = StringArgumentType.getString(ctx, "what").split("\\|");
                    ServerPlayer player = TestCommands.player(ctx);
                    AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
                    ItemStack left = parse(ctx, parts[0], Integer.parseInt(parts[1]));
                    menu.getSlot(0).set(left);
                    menu.getSlot(1).set(parse(ctx, parts[2], Integer.parseInt(parts[3])));
                    menu.setItemName(parts.length > 4 ? parts[4] : left.getHoverName().getString());
                    JsonObject json = new JsonObject();
                    json.addProperty("result", describe(ctx, menu.getSlot(2).getItem()));
                    json.addProperty("damage", menu.getSlot(2).getItem().getDamageValue());
                    json.addProperty("levels", menu.getCost());
                    json.addProperty("materials", menu.repairItemCountCost);
                    return TestCommands.reply(ctx, json);
                }))));
        if (LoadedMods.GRAPPLE) {
            root.then(Commands.literal("hook").then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
                ServerPlayer player = TestCommands.player(ctx);
                TestHook.press(player);
                return TestCommands.reply(ctx, GrappleHooks.isOut(player));
            })));
        }
        if (LoadedMods.ZIPLINE) {
            root.then(Commands.literal("cable").then(Commands.argument("ends", StringArgumentType.greedyString()).executes(ctx -> {
                TestCable.set(StringArgumentType.getString(ctx, "ends"));
                return TestCommands.reply(ctx, "ok");
            })));
        }
    }

    private static ItemStack parse(CommandContext<CommandSourceStack> ctx, String item, int count) throws CommandSyntaxException {
        var parsed = new ItemParser(ctx.getSource().registryAccess()).parse(new StringReader(item));
        return new ItemStack(parsed.item(), count, parsed.components());
    }

    private static String describe(CommandContext<CommandSourceStack> ctx, ItemStack stack) {
        return stack.isEmpty() ? "none" : stack.save(ctx.getSource().registryAccess()).toString();
    }
}
