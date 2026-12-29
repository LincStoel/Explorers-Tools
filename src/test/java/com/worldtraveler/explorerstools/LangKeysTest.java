package com.worldtraveler.explorerstools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every key in {@link ModLang}, and every item's name, has an English value. */
class LangKeysTest {

    private static final List<String> ITEMS = List.of(
            "mossy_amethyst", "surface_warper", "fortress_finder", "portal_rod", "crying_portal_rod", "wither_skull_fragment",
            "glider", "picket_pin", "picket_line");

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

    /** Advancements and attunements name their texts in JSON, where a typo would show as a raw key in game. */
    @Test
    void everyKeyInTheDataFilesHasAnEnglishValue() throws Exception {
        JsonObject lang = english();
        List<String> missing = new ArrayList<>();
        Pattern translate = Pattern.compile("\"translate\"\\s*:\\s*\"([^\"]+)\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/data"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                Matcher matcher = translate.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (!lang.has(matcher.group(1))) {
                        missing.add(file.getFileName() + ": " + matcher.group(1));
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "missing from en_us.json: " + missing);
    }
}
