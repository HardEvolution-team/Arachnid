package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.brain.SpiderBrain;
import java.util.Locale;

/** Text for {@code /arachnid status}. */
public final class SpiderDiagnostics {
    private SpiderDiagnostics() {}

    public static String describe(AbstractArachnid spider) {
        SpiderBrain brain = spider.brain();
        if (brain == null) return "no brain yet";
        return String.format(Locale.ROOT,
                "%s x%.2f%s hp=%.0f/%.0f pos=(%.1f, %.1f, %.1f) up=(%.2f, %.2f, %.2f) mode=%d behavior=%s crouch=%.2f path=%s grid=%s",
                spider.species().id, spider.speedMult(), spider.isWaveMember() ? " event" : "", spider.getHealth(), spider.getMaxHealth(),
                brain.pos.x, brain.pos.y, brain.pos.z, brain.up.x, brain.up.y, brain.up.z, brain.mode, brain.behavior, brain.crouch,
                brain.path == null ? "none" : brain.path.size() + (brain.path.reached ? " reached" : " partial") + " " + brain.lastPathMs + "ms",
                brain.gridInfo());
    }
}
