package com.worldtraveler.explorerstools.testkit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.worldtraveler.explorerstools.afk.AfkManager;
import com.worldtraveler.explorerstools.afk.AfkState;
import com.worldtraveler.explorerstools.compat.ars.ProtectionConfig;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * {@code /ettest}: world state as JSON for the check scripts, and a few actions vanilla
 * commands can't do. Permission 2; RCON runs it at 4.
 */
public final class TestCommands {

    private static final List<Item> OUR_ITEMS = List.of(ModItems.MOSSY_AMETHYST.get(), ModItems.SURFACE_WARPER.get(),
            ModItems.FORTRESS_FINDER.get(), ModItems.PORTAL_ROD.get(), ModItems.CRYING_PORTAL_ROD.get(),
            ModItems.WITHER_SKULL_FRAGMENT.get());

    private TestCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("ettest").requires(s -> s.hasPermission(2));

        root.then(Commands.literal("inv").then(Commands.argument("player", StringArgumentType.word())
                .executes(ctx -> reply(ctx, inventory(player(ctx))))));
        root.then(Commands.literal("state").then(Commands.argument("player", StringArgumentType.word())
                .executes(ctx -> reply(ctx, state(player(ctx))))));
        root.then(Commands.literal("entities").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 128))
                        .executes(ctx -> reply(ctx, entities(ctx.getSource().getLevel(),
                                BlockPosArgument.getBlockPos(ctx, "pos"), IntegerArgumentType.getInteger(ctx, "radius")))))));
        root.then(Commands.literal("block").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .executes(ctx -> reply(ctx, BuiltInRegistries.BLOCK.getKey(ctx.getSource().getLevel()
                        .getBlockState(BlockPosArgument.getBlockPos(ctx, "pos")).getBlock()).toString()))));
        root.then(Commands.literal("drops").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 32))
                        .executes(ctx -> reply(ctx, drops(ctx.getSource().getLevel(),
                                BlockPosArgument.getBlockPos(ctx, "pos"), IntegerArgumentType.getInteger(ctx, "radius")))))));
        root.then(Commands.literal("recipes").executes(ctx -> reply(ctx, recipes(ctx.getSource()))));
        root.then(Commands.literal("loot").then(Commands.argument("table", ResourceLocationArgument.id())
                .then(Commands.argument("rolls", IntegerArgumentType.integer(1, 100000))
                        .then(Commands.argument("looting", IntegerArgumentType.integer(0, 10))
                                .executes(ctx -> reply(ctx, loot(ctx.getSource(), ResourceLocationArgument.getId(ctx, "table"),
                                        IntegerArgumentType.getInteger(ctx, "rolls"), IntegerArgumentType.getInteger(ctx, "looting"), true)))
                                .then(Commands.literal("nokiller").executes(ctx -> reply(ctx, loot(ctx.getSource(),
                                        ResourceLocationArgument.getId(ctx, "table"), IntegerArgumentType.getInteger(ctx, "rolls"),
                                        IntegerArgumentType.getInteger(ctx, "looting"), false))))))));
        root.then(Commands.literal("hold").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("hand", StringArgumentType.word())
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .then(Commands.argument("count", IntegerArgumentType.integer(0, 64)).executes(ctx -> {
                                    ServerPlayer player = player(ctx);
                                    Item item = BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(ctx, "item"));
                                    InteractionHand hand = StringArgumentType.getString(ctx, "hand").equals("off")
                                            ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                                    player.setItemInHand(hand, new ItemStack(item, IntegerArgumentType.getInteger(ctx, "count")));
                                    return reply(ctx, "ok");
                                }))))));
        // As if picked up from a slot, and as if put in the inventory's own 2x2 crafting grid.
        root.then(Commands.literal("cursor").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("item", ResourceLocationArgument.id())
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, 64)).executes(ctx -> {
                            player(ctx).containerMenu.setCarried(new ItemStack(BuiltInRegistries.ITEM.get(
                                    ResourceLocationArgument.getId(ctx, "item")), IntegerArgumentType.getInteger(ctx, "count")));
                            return reply(ctx, "ok");
                        })))));
        root.then(Commands.literal("grid").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("item", ResourceLocationArgument.id())
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, 64)).executes(ctx -> {
                            player(ctx).inventoryMenu.getSlot(1).set(new ItemStack(BuiltInRegistries.ITEM.get(
                                    ResourceLocationArgument.getId(ctx, "item")), IntegerArgumentType.getInteger(ctx, "count")));
                            return reply(ctx, "ok");
                        })))));
        root.then(Commands.literal("resetcd").then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
            ServerPlayer player = player(ctx);
            OUR_ITEMS.forEach(item -> player.getCooldowns().removeCooldown(item));
            return reply(ctx, "ok");
        })));
        root.then(Commands.literal("config").then(Commands.argument("path", StringArgumentType.word())
                .then(Commands.argument("value", StringArgumentType.greedyString())
                        .executes(ctx -> reply(ctx, setConfig(StringArgumentType.getString(ctx, "path"),
                                StringArgumentType.getString(ctx, "value")))))));
        root.then(Commands.literal("spawnvex").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("owner", StringArgumentType.word()).executes(ctx -> reply(ctx, spawnVex(ctx.getSource().getLevel(),
                        BlockPosArgument.getBlockPos(ctx, "pos"), StringArgumentType.getString(ctx, "owner")))))));
        root.then(Commands.literal("pieces").then(Commands.argument("structure", ResourceLocationArgument.id())
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> reply(ctx, pieces(ctx.getSource().getLevel(),
                        ResourceLocationArgument.getId(ctx, "structure"), BlockPosArgument.getBlockPos(ctx, "pos")))))));
        root.then(Commands.literal("protected").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .executes(ctx -> reply(ctx, String.valueOf(ProtectionConfig.isProtected(ctx.getSource().getLevel(),
                        BlockPosArgument.getBlockPos(ctx, "pos")))))));
        root.then(Commands.literal("warper").executes(ctx -> reply(ctx, warperChecks(ctx.getSource().getLevel()))));
        // Structures the Fortress Finder searches, after the YUNG's pivot.
        root.then(Commands.literal("targets").then(Commands.argument("attunement", ResourceLocationArgument.id()).executes(ctx -> {
            JsonArray ids = new JsonArray();
            var access = ctx.getSource().getLevel().registryAccess();
            access.registryOrThrow(com.worldtraveler.explorerstools.attunement.Attunement.REGISTRY)
                    .getOptional(ResourceLocationArgument.getId(ctx, "attunement"))
                    .ifPresent(attunement -> com.worldtraveler.explorerstools.attunement.Attunements.targets(access, attunement)
                            .forEach(holder -> holder.unwrapKey().ifPresent(key -> ids.add(key.location().toString()))));
            return reply(ctx, ids);
        })));
        // Would a natural zombie spawn at x y z be allowed? Posts the spawn position check a real spawn does.
        root.then(Commands.literal("spawncheck").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> {
            ServerLevel level = ctx.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
            var zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            var event = new net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck(zombie, level, MobSpawnType.NATURAL, null);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
            return reply(ctx, event.getResult().name());
        })));
        // How many players count toward sleeping in this level (vanilla's own count, AFK rule included).
        root.then(Commands.literal("sleepcount").executes(ctx -> {
            ServerLevel level = ctx.getSource().getLevel();
            var status = new net.minecraft.server.players.SleepStatus();
            status.update(level.players());
            try {
                var field = net.minecraft.server.players.SleepStatus.class.getDeclaredField("activePlayers");
                field.setAccessible(true);
                return reply(ctx, String.valueOf(field.getInt(status)));
            } catch (ReflectiveOperationException e) {
                return reply(ctx, "error " + e);
            }
        }));
        // Where the nearest start of ONE structure is predicted to be, as /locate would say (even if never built).
        root.then(Commands.literal("nearest").then(Commands.argument("structure", ResourceLocationArgument.id())
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).then(Commands.argument("radius", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                    ServerLevel level = ctx.getSource().getLevel();
                    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
                    var holder = registry.getHolder(ResourceKey.create(Registries.STRUCTURE, ResourceLocationArgument.getId(ctx, "structure")));
                    if (holder.isEmpty()) {
                        return reply(ctx, "{\"error\":\"unknown structure\"}");
                    }
                    var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                            net.minecraft.core.HolderSet.direct(holder.get()), BlockPosArgument.getBlockPos(ctx, "pos"),
                            IntegerArgumentType.getInteger(ctx, "radius"), false);
                    JsonObject json = new JsonObject();
                    json.addProperty("found", found != null);
                    if (found != null) {
                        json.addProperty("x", found.getFirst().getX());
                        json.addProperty("z", found.getFirst().getZ());
                    }
                    return reply(ctx, json);
                })))));
        // Whether a start of the structure was actually generated in the chunk holding (x, z).
        root.then(Commands.literal("startat").then(Commands.argument("structure", ResourceLocationArgument.id())
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                                    .get(ResourceLocationArgument.getId(ctx, "structure"));
                            if (structure == null) {
                                return reply(ctx, "unknown structure");
                            }
                            var chunk = level.getChunk(IntegerArgumentType.getInteger(ctx, "x") >> 4, IntegerArgumentType.getInteger(ctx, "z") >> 4,
                                    net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
                            StructureStart start = chunk.getStartForStructure(structure);
                            return reply(ctx, String.valueOf(start != null && start.isValid()));
                        })))));
        // How often the structure starting in the chunk holding (x, z) has been located, or -1 without one.
        root.then(Commands.literal("located").then(Commands.argument("structure", ResourceLocationArgument.id())
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                                    .get(ResourceLocationArgument.getId(ctx, "structure"));
                            StructureStart start = structure == null ? null : level.getChunk(IntegerArgumentType.getInteger(ctx, "x") >> 4,
                                    IntegerArgumentType.getInteger(ctx, "z") >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS)
                                    .getStartForStructure(structure);
                            return reply(ctx, start == null ? -1 : start.getReferences());
                        })))));
        // An attunement's search with skip_located, for any of these structures (ids with spaces between).
        root.then(Commands.literal("findnew").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("structures", StringArgumentType.greedyString()).executes(ctx -> {
                    var targets = java.util.Arrays.stream(StringArgumentType.getString(ctx, "structures").split(" "))
                            .map(id -> new com.worldtraveler.explorerstools.attunement.Attunement.Target(ResourceLocation.parse(id), false)).toList();
                    var attunement = new com.worldtraveler.explorerstools.attunement.Attunement(Items.STICK.builtInRegistryHolder(), targets,
                            java.util.Optional.empty(), Component.literal("Test"), java.util.Optional.empty(), false, true, List.of(),
                            java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
                    BlockPos found = com.worldtraveler.explorerstools.attunement.Attunements.findNearest(ctx.getSource().getLevel(), attunement,
                            BlockPosArgument.getBlockPos(ctx, "pos"));
                    JsonObject json = new JsonObject();
                    json.addProperty("found", found != null);
                    if (found != null) {
                        json.addProperty("x", found.getX());
                        json.addProperty("z", found.getZ());
                    }
                    return reply(ctx, json);
                }))));
        // Loads just the chunk holding (x, z), as at the edge of what a player loads. /forceload loads those around it too.
        root.then(Commands.literal("loadonly").then(Commands.argument("x", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ctx -> {
                    var chunk = new net.minecraft.world.level.ChunkPos(IntegerArgumentType.getInteger(ctx, "x") >> 4, IntegerArgumentType.getInteger(ctx, "z") >> 4);
                    ctx.getSource().getLevel().getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.FORCED, chunk, 0, chunk);
                    return reply(ctx, "ok");
                }))));
        // The road banks whose cairn is still to come.
        root.then(Commands.literal("banks").executes(ctx -> {
            JsonArray banks = new JsonArray();
            com.worldtraveler.explorerstools.trail.CairnTrails.of(ctx.getSource().getLevel()).unfinishedBanks().forEach(bank -> banks.add(bank.toShortString()));
            JsonObject json = new JsonObject();
            json.add("banks", banks);
            return reply(ctx, json);
        }));
        // Every link of a trail in this level, as [x, y, z, x, y, z].
        root.then(Commands.literal("trail").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
            var trail = com.worldtraveler.explorerstools.trail.CairnTrails.of(ctx.getSource().getLevel()).get(StringArgumentType.getString(ctx, "name"));
            JsonObject json = new JsonObject();
            json.addProperty("cairns", trail == null ? 0 : trail.size());
            JsonArray links = new JsonArray();
            if (trail != null) {
                trail.links().forEach(link -> links.add(link.from().toShortString() + " - " + link.to().toShortString()));
            }
            json.add("links", links);
            return reply(ctx, json);
        })));
        // Crafts an iron pickaxe with this much damage and one of an item, 2x1: the result and what is left of the pickaxe.
        root.then(Commands.literal("chip").then(Commands.argument("item", ResourceLocationArgument.id())
                .then(Commands.argument("damage", IntegerArgumentType.integer(0)).executes(ctx -> {
                    ItemStack pickaxe = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
                    pickaxe.setDamageValue(IntegerArgumentType.getInteger(ctx, "damage"));
                    var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(pickaxe,
                            new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(ctx, "item")))));
                    ServerLevel level = ctx.getSource().getLevel();
                    var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
                    JsonObject json = new JsonObject();
                    json.addProperty("found", recipe.isPresent());
                    recipe.ifPresent(holder -> {
                        ItemStack result = holder.value().assemble(input, level.registryAccess());
                        json.add("result", stackJson(result));
                        json.addProperty("source", String.valueOf(result.get(com.worldtraveler.explorerstools.registry.ModDataComponents.STONE_SOURCE.get())));
                        json.add("pickaxe", stackJson(holder.value().getRemainingItems(input).getFirst()));
                    });
                    return reply(ctx, json);
                }))));
        root.then(Commands.literal("instruct").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("action", StringArgumentType.word())
                        .executes(ctx -> instruct(ctx, ""))
                        .then(Commands.argument("arg", StringArgumentType.greedyString())
                                .executes(ctx -> instruct(ctx, StringArgumentType.getString(ctx, "arg")))))));

        if (ModList.get().isLoaded("ars_nouveau")) {
            com.worldtraveler.explorerstools.testkit.ars.ArsTestCommands.register(root);
        }
        if (com.worldtraveler.explorerstools.compat.viaromana.ViaRomanaCompat.LOADED) {
            com.worldtraveler.explorerstools.testkit.viaromana.RoadTestCommands.register(root);
        }
        com.worldtraveler.explorerstools.testkit.glider.GliderTestCommands.register(root);
        com.worldtraveler.explorerstools.testkit.picket.PicketTestCommands.register(root);
        dispatcher.register(root);
    }

    public static ServerPlayer player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(ctx, "player"));
        if (player == null) {
            throw new CommandSyntaxException(null, Component.literal("no such player"));
        }
        return player;
    }

    public static int reply(CommandContext<CommandSourceStack> ctx, Object message) {
        ctx.getSource().sendSuccess(() -> Component.literal(String.valueOf(message)), false);
        return 1;
    }

    private static int instruct(CommandContext<CommandSourceStack> ctx, String arg) throws CommandSyntaxException {
        PacketDistributor.sendToPlayer(player(ctx), new TestNet.Instruct(StringArgumentType.getString(ctx, "action"), arg));
        return reply(ctx, "sent");
    }

    private static JsonObject stackJson(ItemStack stack) {
        JsonObject json = new JsonObject();
        json.addProperty("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        json.addProperty("count", stack.getCount());
        if (stack.isDamageableItem()) {
            json.addProperty("damage", stack.getDamageValue());
            json.addProperty("maxDamage", stack.getMaxDamage());
        }
        GlobalPos bound = stack.get(ModDataComponents.BOUND_PORTAL.get());
        if (bound != null) {
            json.add("boundPortal", globalPos(bound));
        }
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        if (tracker != null) {
            JsonObject lodestone = tracker.target().map(TestCommands::globalPos).orElseGet(JsonObject::new);
            lodestone.addProperty("tracked", tracker.tracked());
            json.add("lodestone", lodestone);
        }
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            json.addProperty("name", stack.getHoverName().getString());
            var color = stack.get(DataComponents.CUSTOM_NAME).getStyle().getColor();
            json.addProperty("nameColor", color == null ? "none" : color.serialize());
            json.addProperty("nameItalic", stack.get(DataComponents.CUSTOM_NAME).getStyle().isItalic());
        }
        if (stack.has(com.worldtraveler.explorerstools.registry.ModDataComponents.ATTUNED.get())) {
            json.addProperty("attuned", stack.get(com.worldtraveler.explorerstools.registry.ModDataComponents.ATTUNED.get()).toString());
        }
        return json;
    }

    private static JsonObject globalPos(GlobalPos pos) {
        JsonObject json = new JsonObject();
        json.addProperty("dimension", pos.dimension().location().toString());
        json.addProperty("x", pos.pos().getX());
        json.addProperty("y", pos.pos().getY());
        json.addProperty("z", pos.pos().getZ());
        return json;
    }

    private static JsonObject inventory(ServerPlayer player) {
        JsonObject json = new JsonObject();
        json.add("mainHand", stackJson(player.getMainHandItem()));
        json.add("offHand", stackJson(player.getOffhandItem()));
        JsonArray slots = new JsonArray();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                JsonObject entry = stackJson(stack);
                entry.addProperty("slot", slot);
                slots.add(entry);
            }
        }
        json.add("slots", slots);
        JsonObject cooldowns = new JsonObject();
        for (Item item : OUR_ITEMS) {
            if (player.getCooldowns().isOnCooldown(item)) {
                cooldowns.addProperty(BuiltInRegistries.ITEM.getKey(item).toString(), player.getCooldowns().getCooldownPercent(item, 0));
            }
        }
        json.add("cooldowns", cooldowns);
        return json;
    }

    private static JsonObject state(ServerPlayer player) {
        JsonObject json = new JsonObject();
        json.addProperty("x", player.getX());
        json.addProperty("y", player.getY());
        json.addProperty("z", player.getZ());
        json.addProperty("dimension", player.level().dimension().location().toString());
        json.addProperty("health", player.getHealth());
        json.addProperty("food", player.getFoodData().getFoodLevel());
        json.addProperty("saturation", player.getFoodData().getSaturationLevel());
        json.addProperty("fireTicks", player.getRemainingFireTicks());
        json.addProperty("air", player.getAirSupply());
        json.addProperty("frozen", player.getTicksFrozen());
        json.addProperty("xpLevel", player.experienceLevel);
        json.addProperty("usingItem", player.isUsingItem());
        json.addProperty("useItem", player.isUsingItem() ? BuiltInRegistries.ITEM.getKey(player.getUseItem().getItem()).toString() : "");
        json.addProperty("gameMode", player.gameMode.getGameModeForPlayer().getName());
        json.addProperty("displayName", player.getDisplayName().getString());
        Component tab = player.getTabListDisplayName();
        json.addProperty("tabName", tab == null ? "" : tab.getString());
        json.addProperty("container", player.containerMenu == player.inventoryMenu ? "inventory" : player.containerMenu.getClass().getSimpleName());
        AfkState afk = AfkManager.state(player);
        json.addProperty("afk", afk.isAfk());
        json.addProperty("afkCountdown", afk.countdown());
        BlockPos respawnPos = player.getRespawnPosition();
        if (respawnPos != null) {
            JsonObject respawn = new JsonObject();
            respawn.addProperty("dimension", player.getRespawnDimension().location().toString());
            respawn.addProperty("x", respawnPos.getX());
            respawn.addProperty("y", respawnPos.getY());
            respawn.addProperty("z", respawnPos.getZ());
            respawn.addProperty("forced", player.isRespawnForced());
            json.add("respawn", respawn);
        }
        JsonObject attributes = new JsonObject();
        for (Map.Entry<String, Holder<Attribute>> entry : Map.of("movement_speed", Attributes.MOVEMENT_SPEED,
                "jump_strength", Attributes.JUMP_STRENGTH, "gravity", Attributes.GRAVITY,
                "block_interaction_range", Attributes.BLOCK_INTERACTION_RANGE,
                "entity_interaction_range", Attributes.ENTITY_INTERACTION_RANGE,
                "block_break_speed", Attributes.BLOCK_BREAK_SPEED).entrySet()) {
            var instance = player.getAttribute(entry.getValue());
            if (instance != null) {
                JsonObject attribute = new JsonObject();
                attribute.addProperty("value", instance.getValue());
                attribute.addProperty("base", instance.getBaseValue());
                attribute.addProperty("modifiers", instance.getModifiers().size());
                attributes.add(entry.getKey(), attribute);
            }
        }
        json.add("attributes", attributes);
        json.add("effects", effects(player));
        return json;
    }

    private static JsonArray effects(LivingEntity entity) {
        JsonArray effects = new JsonArray();
        for (MobEffectInstance effect : entity.getActiveEffects()) {
            JsonObject json = new JsonObject();
            json.addProperty("id", effect.getEffect().unwrapKey().map(k -> k.location().toString()).orElse("?"));
            json.addProperty("duration", effect.getDuration());
            json.addProperty("ambient", effect.isAmbient());
            json.addProperty("visible", effect.isVisible());
            effects.add(json);
        }
        return effects;
    }

    private static JsonArray entities(ServerLevel level, BlockPos pos, int radius) {
        JsonArray list = new JsonArray();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(radius))) {
            JsonObject json = new JsonObject();
            json.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            json.addProperty("uuid", entity.getUUID().toString());
            json.addProperty("name", entity.getName().getString());
            json.addProperty("customName", entity.hasCustomName() ? entity.getCustomName().getString() : "");
            json.addProperty("nameVisible", entity.isCustomNameVisible());
            json.addProperty("x", entity.getX());
            json.addProperty("y", entity.getY());
            json.addProperty("z", entity.getZ());
            json.addProperty("health", entity.getHealth());
            if (entity instanceof Villager villager) {
                json.addProperty("villagerType", BuiltInRegistries.VILLAGER_TYPE.getKey(villager.getVillagerData().getType()).toString());
            }
            if (entity instanceof Mob mob) {
                json.addProperty("persistent", mob.isPersistenceRequired());
                json.addProperty("target", mob.getTarget() == null ? "" : mob.getTarget().getName().getString());
            }
            if (entity instanceof Vex vex) {
                json.addProperty("owner", vex.getOwner() == null ? "" : vex.getOwner().getUUID().toString());
            }
            json.addProperty("traderRefused", entity.hasData(ModAttachments.TRADER_REFUSED) && entity.getData(ModAttachments.TRADER_REFUSED));
            json.add("effects", effects(entity));
            list.add(json);
        }
        return list;
    }

    /** Loose item entities and every container block (with its contents and waterlogging) around pos. */
    private static JsonObject drops(ServerLevel level, BlockPos pos, int radius) {
        JsonObject json = new JsonObject();
        JsonArray items = new JsonArray();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(radius))) {
            items.add(stackJson(entity.getItem()));
        }
        json.add("items", items);
        JsonArray containers = new JsonArray();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))) {
            if (level.getBlockEntity(at) instanceof Container container) {
                JsonObject chest = new JsonObject();
                BlockState state = level.getBlockState(at);
                chest.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                chest.addProperty("x", at.getX());
                chest.addProperty("y", at.getY());
                chest.addProperty("z", at.getZ());
                chest.addProperty("waterlogged", state.hasProperty(BlockStateProperties.WATERLOGGED)
                        && state.getValue(BlockStateProperties.WATERLOGGED));
                JsonArray contents = new JsonArray();
                for (int i = 0; i < container.getContainerSize(); i++) {
                    if (!container.getItem(i).isEmpty()) {
                        contents.add(stackJson(container.getItem(i)));
                    }
                }
                chest.add("items", contents);
                containers.add(chest);
            }
        }
        json.add("containers", containers);
        return json;
    }

    private static JsonObject recipes(CommandSourceStack source) {
        JsonObject json = new JsonObject();
        JsonArray ids = new JsonArray();
        for (RecipeHolder<?> holder : source.getServer().getRecipeManager().getRecipes()) {
            ResourceLocation id = holder.id();
            if (id.getNamespace().equals("explorerstools")) {
                ids.add(id.toString());
            }
        }
        json.add("explorerstools", ids);
        return json;
    }

    /** Rolls an entity loot table as if a player killed the mob with a Looting sword; counts every item. */
    private static JsonObject loot(CommandSourceStack source, ResourceLocation tableId, int rolls, int looting, boolean playerKill) {
        ServerLevel level = source.getLevel();
        LootTable table = source.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, tableId));
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(tableId.getNamespace(),
                tableId.getPath().replace("entities/", "")));
        Entity victim = type.create(level);
        FakePlayer killer = FakePlayerFactory.getMinecraft(level);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        if (looting > 0) {
            sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), looting);
        }
        killer.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Vec3 origin = source.getPosition();
        Map<String, Integer> totals = new TreeMap<>();
        Map<String, Integer> rollsWith = new TreeMap<>();
        for (int i = 0; i < rolls; i++) {
            LootParams.Builder builder = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, victim)
                    .withParameter(LootContextParams.ORIGIN, origin);
            if (playerKill) {
                builder.withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(killer))
                        .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, killer)
                        .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer)
                        .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer);
            } else {
                // Killed by something else (a farm's lava blade, say): no player anywhere in the context.
                builder.withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().lava());
            }
            LootParams params = builder.create(LootContextParamSets.ENTITY);
            ObjectArrayList<ItemStack> drops = table.getRandomItems(params);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (ItemStack drop : drops) {
                String id = BuiltInRegistries.ITEM.getKey(drop.getItem()).toString();
                totals.merge(id, drop.getCount(), Integer::sum);
                if (seen.add(id)) {
                    rollsWith.merge(id, 1, Integer::sum);
                }
            }
        }
        killer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        JsonObject json = new JsonObject();
        json.addProperty("rolls", rolls);
        json.addProperty("looting", looting);
        JsonObject totalJson = new JsonObject();
        totals.forEach(totalJson::addProperty);
        JsonObject withJson = new JsonObject();
        rollsWith.forEach(withJson::addProperty);
        json.add("totals", totalJson);
        json.add("rollsWith", withJson);
        return json;
    }

    /** Sets a server-config value live, by dotted path, parsing the value to the entry's type. */
    @SuppressWarnings("unchecked")
    private static String setConfig(String path, String value) {
        Object entry = ServerConfig.SPEC.getValues().get(path);
        if (!(entry instanceof ModConfigSpec.ConfigValue<?> configValue)) {
            return "no config value " + path;
        }
        Object current = configValue.get();
        Object parsed;
        if (current instanceof Boolean) {
            parsed = Boolean.parseBoolean(value);
        } else if (current instanceof Integer) {
            parsed = Integer.parseInt(value);
        } else if (current instanceof Double) {
            parsed = Double.parseDouble(value);
        } else if (current instanceof Enum<?> constant) {
            parsed = Arrays.stream(constant.getDeclaringClass().getEnumConstants())
                    .filter(option -> option.toString().equalsIgnoreCase(value)).findFirst().orElseThrow();
        } else if (current instanceof List<?>) {
            parsed = value.equals("-") ? List.of() : Arrays.stream(value.split(",")).map(String::trim).toList();
        } else {
            parsed = value;
        }
        ((ModConfigSpec.ConfigValue<Object>) configValue).set(parsed);
        ProtectionConfig.reload();
        return path + " = " + configValue.get();
    }

    /** Spawns a vex the way an evoker's summon goal does: owner set before the vex joins the level. */
    private static String spawnVex(ServerLevel level, BlockPos pos, String owner) {
        Vex vex = EntityType.VEX.create(level);
        if (vex == null) {
            return "failed";
        }
        vex.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        vex.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null);
        if (!owner.equals("none")) {
            Entity entity = level.getEntity(UUID.fromString(owner));
            if (entity instanceof Mob mob) {
                vex.setOwner(mob);
            }
        }
        level.addFreshEntity(vex);
        return vex.getUUID().toString();
    }

    /**
     * The Surface Warper's durability is its use count, so nothing may restore or enchant it:
     * crafting-grid repair of two worn warpers, enchanting-table, and anvil book routes.
     */
    private static JsonObject warperChecks(ServerLevel level) {
        ItemStack worn = new ItemStack(ModItems.SURFACE_WARPER.get());
        worn.setDamageValue(1);
        net.minecraft.world.item.crafting.CraftingInput grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1,
                List.of(worn.copy(), worn.copy()));
        var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level);
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        JsonObject json = new JsonObject();
        json.addProperty("gridRepair", recipe.map(r -> r.id().toString()).orElse(""));
        json.addProperty("repairable", worn.isRepairable());
        json.addProperty("enchantable", worn.isEnchantable());
        json.addProperty("mending", worn.supportsEnchantment(enchantments.getOrThrow(Enchantments.MENDING)));
        json.addProperty("unbreaking", worn.supportsEnchantment(enchantments.getOrThrow(Enchantments.UNBREAKING)));
        json.addProperty("bookEnchantable", worn.isBookEnchantable(new ItemStack(Items.ENCHANTED_BOOK)));
        json.addProperty("maxDamage", worn.getMaxDamage());
        json.addProperty("maxStack", worn.getMaxStackSize());
        json.addProperty("foil", worn.hasFoil());
        return json;
    }

    /** The start of {@code structure} whose bounds contain {@code pos}, and its pieces' boxes. */
    private static JsonObject pieces(ServerLevel level, ResourceLocation structureId, BlockPos pos) {
        JsonObject json = new JsonObject();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structureId);
        if (structure == null) {
            json.addProperty("error", "unknown structure");
            return json;
        }
        StructureStart start = level.structureManager().getStructureAt(pos, structure);
        json.addProperty("valid", start.isValid());
        if (start.isValid()) {
            json.add("bounds", box(start.getBoundingBox()));
            JsonArray pieces = new JsonArray();
            for (StructurePiece piece : start.getPieces()) {
                pieces.add(box(piece.getBoundingBox()));
            }
            json.add("pieces", pieces);
        }
        return json;
    }

    private static JsonArray box(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        JsonArray json = new JsonArray();
        json.add(box.minX());
        json.add(box.minY());
        json.add(box.minZ());
        json.add(box.maxX());
        json.add(box.maxY());
        json.add(box.maxZ());
        return json;
    }
}
