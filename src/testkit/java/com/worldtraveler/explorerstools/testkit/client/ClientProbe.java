package com.worldtraveler.explorerstools.testkit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.worldtraveler.explorerstools.afk.AfkClientState;
import com.worldtraveler.explorerstools.testkit.TestNet;
import com.worldtraveler.explorerstools.testkit.TestkitMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client half of the harness, adapted from crop_climates' stress probe. Every system chat
 * and action-bar line goes to {@code test-chat.txt}. On instruction from the server it holds
 * or taps keys (the real input path, so item use, dropping and screens behave exactly as for
 * a player), runs commands as TestBot, captures tooltips with Shift forced down (see
 * {@code ScreenMixin}), dumps the creative tab, reports client-side state to
 * {@code test-client.jsonl}, and takes screenshots.
 */
@EventBusSubscriber(modid = TestkitMod.MOD_ID, value = Dist.CLIENT)
public final class ClientProbe {

    public static volatile boolean forceShift;

    private static final Map<KeyMapping, Integer> HELD = new HashMap<>();
    private static final List<Delayed> DELAYED = new ArrayList<>();

    private record Delayed(int[] ticks, Runnable task) {
    }

    private ClientProbe() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        for (Iterator<Map.Entry<KeyMapping, Integer>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<KeyMapping, Integer> entry = it.next();
            if (entry.getValue() <= 0) {
                entry.getKey().setDown(false);
                it.remove();
            } else {
                entry.getKey().setDown(true);
                entry.setValue(entry.getValue() - 1);
            }
        }
        for (Iterator<Delayed> it = DELAYED.iterator(); it.hasNext(); ) {
            Delayed delayed = it.next();
            if (--delayed.ticks()[0] <= 0) {
                it.remove();
                delayed.task().run();
            }
        }
    }

    /** How far the camera has been from the riding player's eyes since the last "trace": lowest, highest, latest. */
    private static final double[] CAMERA = new double[3];

    @SubscribeEvent
    public static void onFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        if (mc.player != null && mc.player.isPassenger() && camera.isInitialized()) {
            CAMERA[2] = camera.getPosition().y - mc.player.getEyePosition(camera.getPartialTickTime()).y;
            CAMERA[0] = Math.min(CAMERA[0], CAMERA[2]);
            CAMERA[1] = Math.max(CAMERA[1], CAMERA[2]);
        }
    }

    @SubscribeEvent
    public static void onSystemChat(ClientChatReceivedEvent.System event) {
        append("test-chat.txt", (event.isOverlay() ? "[overlay] " : "[chat] ") + event.getMessage().getString()
                + System.lineSeparator());
    }

    public static void logGui(Component message) {
        append("test-chat.txt", "[gui] " + message.getString() + System.lineSeparator());
    }

    public static void handle(TestNet.Instruct payload) {
        Minecraft mc = Minecraft.getInstance();
        String arg = payload.arg();
        switch (payload.action()) {
            // "use 70": hold a key for n ticks. A click is queued too, so actions that start on a click (use) start.
            case "hold" -> {
                String[] parts = arg.split(" ");
                KeyMapping key = key(mc, parts[0]);
                KeyMapping.click(key.getKey());
                HELD.put(key, Integer.parseInt(parts[1]));
            }
            case "press" -> {
                KeyMapping key = key(mc, arg);
                KeyMapping.click(key.getKey());
                HELD.put(key, 1);
            }
            // "key.explorerstools.x ALT G": click a mod's key by its name, once its default is seen to be that. Nothing here can
            // hold a real Alt, so the modifier is taken off for the click.
            case "presskey" -> {
                String[] parts = arg.split(" ");
                for (KeyMapping key : mc.options.keyMappings) {
                    if (key.getName().equals(parts[0]) && key.getDefaultKeyModifier().name().equals(parts[1])
                            && key.getDefaultKey().getName().equals("key.keyboard." + parts[2])) {
                        var modifier = key.getKeyModifier();
                        var code = key.getKey();
                        key.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.NONE, code);
                        KeyMapping.resetMapping();
                        KeyMapping.click(code);
                        key.setKeyModifierAndCode(modifier, code);
                        KeyMapping.resetMapping();
                    }
                }
            }
            case "release" -> {
                KeyMapping key = key(mc, arg);
                HELD.remove(key);
                key.setDown(false);
            }
            case "cmd" -> {
                if (mc.player != null) {
                    mc.player.connection.sendCommand(arg.startsWith("/") ? arg.substring(1) : arg);
                }
            }
            // Try to open the inventory the way a player does, then report what screen is up.
            case "inventory" -> {
                KeyMapping.click(mc.options.keyInventory.getKey());
                DELAYED.add(new Delayed(new int[]{3}, () -> {
                    String screen = mc.screen == null ? "none" : mc.screen.getClass().getSimpleName();
                    append("test-chat.txt", "[screen] " + screen + System.lineSeparator());
                    if (mc.screen != null) {
                        mc.setScreen(null);
                    }
                }));
            }
            case "shot" -> Screenshot.grab(mc.gameDirectory, arg + ".png", mc.getMainRenderTarget(),
                    message -> append("test-shots.txt", arg + ": " + message.getString() + System.lineSeparator()));
            case "tooltip" -> captureTooltip(mc, arg);
            case "tab" -> dumpTab(mc);
            case "report" -> report(mc, arg);
            case "respawn" -> {
                if (mc.player != null) {
                    mc.player.respawn();
                }
            }
            case "openinv" -> {
                if (mc.player != null) {
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                }
            }
            // "36 0 PICKUP": click a slot of the open screen, as the mouse or a hotkey does. The numbers are the player inventory's.
            case "click" -> clickSlot(mc, arg.split(" "));
            case "closescreen" -> mc.setScreen(null);
            // As Escape does, for screens that save as they close.
            case "escape" -> {
                if (mc.screen != null) {
                    mc.screen.onClose();
                }
            }
            case "quit" -> mc.stop();
            // Look around by some degrees: activity, as far as the server can tell.
            case "turn" -> {
                if (mc.player != null) {
                    mc.player.setYRot(mc.player.getYRot() + Float.parseFloat(arg));
                }
            }
            case "trace" -> java.util.Arrays.fill(CAMERA, 0);
            case "bobbing" -> mc.options.bobView().set(Boolean.parseBoolean(arg));
            // Any key by part of its name, such as another mod's inventory screen.
            case "anykey" -> java.util.Arrays.stream(mc.options.keyMappings).filter(key -> key.getName().contains(arg))
                    .forEach(key -> KeyMapping.click(key.getKey()));
            case "view" -> mc.options.setCameraType(net.minecraft.client.CameraType.valueOf(arg));
            case "cable" -> com.worldtraveler.explorerstools.testkit.glider.TestCable.set(arg);
            case "jei" -> JeiProbe.handle(mc, arg);
            default -> append("test-chat.txt", "[probe] unknown action " + payload.action() + System.lineSeparator());
        }
    }

    private static void clickSlot(Minecraft mc, String[] parts) {
        int id = Integer.parseInt(parts[0]);
        int button = Integer.parseInt(parts[1]);
        ClickType type = ClickType.valueOf(parts[2]);
        if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
            append("test-chat.txt", "[probe] no container screen to click" + System.lineSeparator());
            return;
        }
        try {
            if (screen instanceof CreativeModeInventoryScreen) {
                // The tab that shows the player's own slots.
                CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(net.minecraft.world.item.CreativeModeTabs.INVENTORY);
                var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                select.setAccessible(true);
                select.invoke(screen, tab);
            }
            var click = AbstractContainerScreen.class.getDeclaredMethod("slotClicked", Slot.class, int.class, int.class, ClickType.class);
            click.setAccessible(true);
            Slot slot = screen.getMenu().getSlot(id);
            click.invoke(screen, slot, slot.index, button, type);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyMapping key(Minecraft mc, String name) {
        return switch (name) {
            case "use" -> mc.options.keyUse;
            case "attack" -> mc.options.keyAttack;
            case "drop" -> mc.options.keyDrop;
            case "sneak" -> mc.options.keyShift;
            case "swap" -> mc.options.keySwapOffhand;
            case "slot1" -> mc.options.keyHotbarSlots[0];
            case "inventory" -> mc.options.keyInventory;
            case "playerlist" -> mc.options.keyPlayerList;
            case "jump" -> mc.options.keyJump;
            case "forward" -> mc.options.keyUp;
            case "left" -> mc.options.keyLeft;
            case "right" -> mc.options.keyRight;
            case "back" -> mc.options.keyDown;
            default -> throw new IllegalArgumentException("unknown key " + name);
        };
    }

    /** {@code hand} captures the held item (with its components); anything else is an item id. */
    private static void captureTooltip(Minecraft mc, String what) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        ItemStack stack = what.equals("hand") ? mc.player.getMainHandItem()
                : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(what)));
        StringBuilder out = new StringBuilder("== " + what + System.lineSeparator());
        for (boolean shift : new boolean[]{false, true}) {
            forceShift = shift;
            try {
                List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
                out.append(shift ? "[shift]" : "[plain]").append(System.lineSeparator());
                for (Component line : lines) {
                    // The line's own colour; none means the tooltip default (white).
                    var color = line.getStyle().getColor();
                    out.append("  ").append(line.getString()).append("  [color=")
                            .append(color == null ? "none" : color.serialize()).append("]").append(System.lineSeparator());
                }
            } finally {
                forceShift = false;
            }
        }
        append("test-tooltips.txt", out.toString());
    }

    private static void dumpTab(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath("explorerstools", "explorerstools"));
        JsonArray items = new JsonArray();
        if (tab != null) {
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(mc.level.enabledFeatures(), true, mc.level.registryAccess()));
            for (ItemStack stack : tab.getDisplayItems()) {
                items.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
        JsonObject line = new JsonObject();
        line.addProperty("tag", "tab");
        line.add("items", items);
        append("test-client.jsonl", line + System.lineSeparator());
    }

    /** One JSON line of client-side state, labelled {@code tag}. */
    private static void report(Minecraft mc, String tag) {
        JsonObject line = new JsonObject();
        line.addProperty("tag", tag);
        if (mc.player != null && mc.level != null) {
            line.addProperty("afk", AfkClientState.isAfk(mc.player));
            line.addProperty("usingItem", mc.player.isUsingItem());
            line.addProperty("screen", mc.screen == null ? "none" : mc.screen.getClass().getSimpleName());
            line.addProperty("blockReach", mc.player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE));
            line.addProperty("x", mc.player.getX());
            line.addProperty("y", mc.player.getY());
            line.addProperty("z", mc.player.getZ());
            line.addProperty("yaw", mc.player.getYRot());
            line.addProperty("pitch", mc.player.getXRot());
            line.addProperty("gliding", com.worldtraveler.explorerstools.glider.Gliders.isGliding(mc.player));
            line.addProperty("view", mc.options.getCameraType().name());
            line.add("limbs", limbs(mc));
            line.add("frames", PoseProbe.drain());
            line.add("parts", PoseProbe.drainParts());
            line.addProperty("motionY", mc.player.getDeltaMovement().y);
            line.addProperty("onZipline", com.worldtraveler.explorerstools.compat.LoadedMods.ZIPLINE
                    && com.worldtraveler.explorerstools.compat.zipline.Ziplines.isRiding(mc.player));
            line.addProperty("cameraLowest", CAMERA[0]);
            line.addProperty("cameraHighest", CAMERA[1]);
            line.addProperty("cameraNow", CAMERA[2]);
            if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                    && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                line.addProperty("hit", hit.getBlockPos().toShortString() + " "
                        + BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(hit.getBlockPos()).getBlock()));
            } else {
                line.addProperty("hit", mc.hitResult == null ? "null" : mc.hitResult.getType().name());
            }
            JsonObject names = new JsonObject();
            for (Player player : mc.level.players()) {
                names.addProperty(player.getGameProfile().getName(), player.getDisplayName().getString());
            }
            line.add("names", names);
            JsonArray picketed = new JsonArray();
            mc.level.entitiesForRendering().forEach(entity -> {
                if (com.worldtraveler.explorerstools.client.PicketNames.isNamed(entity)) {
                    picketed.add(entity.getName().getString());
                }
            });
            line.add("picketed", picketed);
            line.addProperty("trail", com.worldtraveler.explorerstools.client.TrailRenderer.describe());
            line.addProperty("byRoad", String.join("; ", com.worldtraveler.explorerstools.client.TrailRenderer.describeRoads()));
        }
        append("test-client.jsonl", line + System.lineSeparator());
    }

    /** The angles TestBot's model was last drawn with, after every mod has had its say. */
    private static JsonObject limbs(Minecraft mc) {
        JsonObject limbs = new JsonObject();
        if (mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
            var model = renderer.getModel();
            java.util.Map.of("rightArm", model.rightArm, "leftArm", model.leftArm, "rightLeg", model.rightLeg, "leftLeg", model.leftLeg,
                    "body", model.body).forEach((name, part) -> {
                JsonArray angles = new JsonArray();
                angles.add(part.xRot);
                angles.add(part.yRot);
                angles.add(part.zRot);
                limbs.add(name, angles);
            });
        }
        return limbs;
    }

    private static void append(String file, String text) {
        Path path = Minecraft.getInstance().gameDirectory.toPath().resolve(file);
        try {
            Files.writeString(path, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
