package com.electrifiedded.arachnid.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

/** The cut-out spiders of crawl/crawlers.json (read from the player's original jar). */
final class CrawlerArt {
    private static List<CrawlerArt> loaded;

    final ResourceLocation atlas;
    private final int atlasWidth, atlasHeight;
    final double size, centreX, centreY;
    final Piece body;
    final List<CrawlerLeg> legs = new ArrayList<>();

    private CrawlerArt(JsonObject json) {
        atlas = new ResourceLocation("arachnid", "textures/gui/crawlers/" + json.get("key").getAsString() + ".png");
        double[] atlasSize = numbers(json, "atlas");
        atlasWidth = (int) atlasSize[0];
        atlasHeight = (int) atlasSize[1];
        size = json.get("size").getAsDouble();
        double[] centre = numbers(json, "center");
        centreX = centre[0];
        centreY = centre[1];
        body = new Piece(numbers(json, "body"));
        for (JsonElement leg : json.getAsJsonArray("legs")) legs.add(new CrawlerLeg(leg.getAsJsonObject()));
    }

    static double[] numbers(JsonObject json, String name) {
        List<Double> values = new ArrayList<>();
        json.getAsJsonArray(name).forEach(v -> values.add(v.getAsDouble()));
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    void draw(Piece piece) {
        int[] r = piece.rect;
        Gui.drawScaledCustomSizeModalRect(r[0], r[1], r[4], r[5], r[6], r[7], r[2], r[3], atlasWidth, atlasHeight);
    }

    /** where a part sits on the model and where its pixels are in the atlas: x y w h u v uw vh */
    static final class Piece {
        private final int[] rect = new int[8];

        Piece(double[] values) {
            for (int i = 0; i < rect.length; i++) rect[i] = (int) values[i];
        }
    }

    static synchronized List<CrawlerArt> all() {
        if (loaded != null) return loaded;
        List<CrawlerArt> art = new ArrayList<>();
        ResourceLocation index = new ResourceLocation("arachnid", "crawl/crawlers.json");
        try (Reader in = new InputStreamReader(Minecraft.getMinecraft().getResourceManager().getResource(index).getInputStream(),
                StandardCharsets.UTF_8)) {
            for (JsonElement entry : new JsonParser().parse(in).getAsJsonArray()) art.add(new CrawlerArt(entry.getAsJsonObject()));
        } catch (Exception ex) {
            LogManager.getLogger("arachnid").warn("[ARACHNID] could not load the menu crawlers", ex);
        }
        loaded = Collections.unmodifiableList(art);
        return loaded;
    }
}
