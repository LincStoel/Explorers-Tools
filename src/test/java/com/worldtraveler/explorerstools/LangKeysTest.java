package com.worldtraveler.explorerstools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every key in {@link ModLang}, and every item's name, has an English value. */
class LangKeysTest {

    private static final List<String> ITEMS = List.of(
            "mossy_amethyst", "surface_warper", "fortress_finder", "portal_rod", "crying_portal_rod", "wither_skull_fragment");

    private static JsonObject english() throws Exception {
        try (InputStream in = LangKeysTest.class.getResourceAsStream("/assets/explorerstools/lang/en_us.json")) {
            assertNotNull(in, "en_us.json not on the test classpath");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyModLangKeyHasAnEnglishValue() throws Exception {
        JsonObject lang = english();
        List<String> missing = new ArrayList<>();
        for (Field field : ModLang.class.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers()) && Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                String key = (String) field.get(null);
                if (!lang.has(key)) {
                    missing.add(field.getName() + " = " + key);
                }
            }
        }
        assertTrue(missing.isEmpty(), "missing from en_us.json: " + missing);
    }

    @Test
    void everyItemHasAName() throws Exception {
        JsonObject lang = english();
        for (String item : ITEMS) {
            assertTrue(lang.has("item.explorerstools." + item), item);
        }
    }
}
