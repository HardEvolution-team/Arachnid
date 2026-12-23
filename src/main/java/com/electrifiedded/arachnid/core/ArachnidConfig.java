package com.electrifiedded.arachnid.core;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

/** config/arachnid.cfg - same keys and defaults as the 1.20 ForgeConfigSpec. */
public final class ArachnidConfig {
    public enum Mode { BALANCED, NIGHTMARE }

    private static Configuration cfg;
    public static boolean EVENTS = true, EVENTS_IN_CREATIVE = false, AMBIENT_WEBS = true, LIMB_LOSS = true, NATURAL_SPAWNS = true, BURROWS = true, CAVE_WEBS = true;
    public static int EVENT_MIN_MINUTES = 10, EVENT_MAX_MINUTES = 15, WEB_MIN_MINUTES = 3, WEB_MAX_MINUTES = 6;
    public static Mode MODE = Mode.BALANCED;

    public static void load(File file) {
        cfg = new Configuration(file);
        cfg.load();
        MODE = "NIGHTMARE".equalsIgnoreCase(cfg.getString("difficulty", "general", "BALANCED",
                "ARACHNID difficulty. BALANCED: the settings below. NIGHTMARE: spider events every 5-10 minutes and spiders spawn "
                        + "on their own in the dark about ten times as often.", new String[]{"BALANCED", "NIGHTMARE"})) ? Mode.NIGHTMARE : Mode.BALANCED;
        EVENTS = cfg.getBoolean("enabled", "events", true, "Spawn spider events near players every so often");
        EVENT_MIN_MINUTES = cfg.getInt("minMinutes", "events", 10, 1, 600, "Shortest time between spider events, in minutes");
        EVENT_MAX_MINUTES = cfg.getInt("maxMinutes", "events", 15, 1, 600, "Longest time between spider events, in minutes");
        EVENTS_IN_CREATIVE = cfg.getBoolean("includeCreative", "events", false, "Also run events for players in creative mode");
        AMBIENT_WEBS = cfg.getBoolean("enabled", "cobwebs", true, "Occasionally place cobwebs near players (needs the mobGriefing game rule)");
        WEB_MIN_MINUTES = cfg.getInt("minMinutes", "cobwebs", 3, 1, 600, "");
        WEB_MAX_MINUTES = cfg.getInt("maxMinutes", "cobwebs", 6, 1, 600, "");
        LIMB_LOSS = cfg.getBoolean("enabled", "limbs", true, "A Kukulcania bite tears off one of the player's limbs");
        NATURAL_SPAWNS = cfg.getBoolean("enabled", "naturalSpawns", true,
                "Spiders occasionally spawn on their own in complete darkness (light level 0) in the Overworld. Rare.");
        BURROWS = cfg.getBoolean("burrows", "worldgen", true, "Generate spider burrows (a shaft with a wolf spider, birdeater or giant spider at the bottom)");
        CAVE_WEBS = cfg.getBoolean("caveWebs", "worldgen", true, "Generate cobwebs hanging from the roofs of big caves");
        if (cfg.hasChanged()) cfg.save();
    }

    public static boolean nightmare() { return MODE == Mode.NIGHTMARE; }

    public static int eventMinMinutes() { return nightmare() ? 5 : EVENT_MIN_MINUTES; }

    public static int eventMaxMinutes() { return nightmare() ? 10 : Math.max(EVENT_MIN_MINUTES, EVENT_MAX_MINUTES); }

    public static void setMode(Mode m) {
        MODE = m;
        if (cfg != null) {
            cfg.get("general", "difficulty", "BALANCED").set(m.name());
            cfg.save();
        }
    }

    private ArachnidConfig() {}
}
