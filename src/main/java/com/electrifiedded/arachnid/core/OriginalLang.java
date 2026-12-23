package com.electrifiedded.arachnid.core;

import com.electrifiedded.archaiclib.original.OriginalModAssets;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * No translations are shipped: the language file the game asks for is made on the fly from the one in the
 * player's original jar, with the {@code .name} keys that 1.12 uses for entities and items added.
 */
public final class OriginalLang {
    private OriginalLang() {}

    public static void register(String domain) {
        OriginalModAssets.alias(domain, "lang/en_us.lang", "lang/en_us.json");
        String served = "assets/" + domain + "/lang/en_us.lang";
        OriginalModAssets.addTransformer((path, data) -> served.equalsIgnoreCase(path) ? toLang(data) : data);
    }

    private static byte[] toLang(byte[] json) {
        JsonObject entries = new JsonParser().parse(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
        StringBuilder lang = new StringBuilder();
        for (Map.Entry<String, com.google.gson.JsonElement> entry : entries.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue().getAsString().replace("\n", " ");
            lang.append(key).append('=').append(value).append('\n');
            if (key.startsWith("entity.") || key.startsWith("item.")) lang.append(key).append(".name=").append(value).append('\n');
        }
        return lang.toString().getBytes(StandardCharsets.UTF_8);
    }
}
