package com.worldtraveler.explorerstools.testkit.client;

import com.google.gson.JsonObject;
import com.worldtraveler.explorerstools.testkit.TestkitMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;

/**
 * The harness's view of JEI: its own JEI plugin keeps the runtime, so the probe can report which
 * explorerstools categories exist and how many pages each has, and open a page for a screenshot.
 */
public final class JeiProbe {

    private static volatile IJeiRuntime runtime;

    @JeiPlugin
    public static final class Plugin implements IModPlugin {
        @Override
        public ResourceLocation getPluginUid() {
            return ResourceLocation.fromNamespaceAndPath(TestkitMod.MOD_ID, "jei_probe");
        }

        @Override
        public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
            runtime = jeiRuntime;
        }

        @Override
        public void onRuntimeUnavailable() {
            runtime = null;
        }
    }

    private JeiProbe() {
    }

    /** {@code dump}, or {@code show <item> <input|output>}. */
    static void handle(Minecraft mc, String arg) {
        IJeiRuntime jei = runtime;
        String[] parts = arg.split(" ");
        if (parts[0].equals("dump")) {
            JsonObject line = new JsonObject();
            line.addProperty("tag", "jei");
            line.addProperty("runtime", jei != null);
            if (jei != null) {
                JsonObject counts = new JsonObject();
                for (String path : List.of("infusion", "portal_binding", "attunement")) {
                    var type = jei.getRecipeManager().getRecipeType(ResourceLocation.fromNamespaceAndPath("explorerstools", path));
                    counts.addProperty(path, type.map(t -> count(jei, t)).orElse(-1L));
                }
                line.add("recipes", counts);
            }
            write(mc, line.toString());
        } else if (parts[0].equals("show") && jei != null) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(parts[1])));
            RecipeIngredientRole role = parts.length > 2 && parts[2].equals("input") ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
            jei.getRecipesGui().show(jei.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack));
        }
    }

    private static <T> long count(IJeiRuntime jei, RecipeType<T> type) {
        return jei.getRecipeManager().createRecipeLookup(type).get().count();
    }

    private static void write(Minecraft mc, String json) {
        try {
            Files.writeString(mc.gameDirectory.toPath().resolve("test-client.jsonl"), json + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (java.io.IOException ignored) {
        }
    }
}
