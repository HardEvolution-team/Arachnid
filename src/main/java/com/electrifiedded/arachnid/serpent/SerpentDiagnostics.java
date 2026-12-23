package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.brain.SnakeBrain;
import java.util.Locale;
import org.joml.Vector3d;

/** Text for the {@code /arachnid snake} commands. */
public final class SerpentDiagnostics {
    private SerpentDiagnostics() {}

    public static String profile(TitanoboaEntity snake) {
        StringBuilder sb = new StringBuilder("room/size:");
        for (double s = 0.0; s <= snake.rig.bodyLen; s += 2.0) {
            Vector3d p = snake.trail.pos(s, new Vector3d());
            sb.append(String.format(Locale.ROOT, " [%.0f %.1f,%.1f,%.1f r%.2f k%.2f]", s, p.x, p.y, p.z, snake.trail.avail(s),
                    Math.min(1.0, snake.trail.avail(s) / snake.rig.modelRadius(s))));
        }
        return sb.toString();
    }

    public static String describe(TitanoboaEntity snake) {
        SnakeBrain brain = snake.brain;
        if (brain == null || snake.trail.size() < 2) return "titanoboa: no body yet";
        Vector3d h = snake.snout();
        return String.format(Locale.ROOT,
                "titanoboa %d: snout %.1f %.1f %.1f head x%.2f room %.2f amp %.2f moving %s bridging %s direct %s falling %s stuck %d retreating %s gaveup %s path %s grid %s mouth %.2f selfgap %.2f steps %d blocked %d pts %d len %.1f digest %d",
                snake.getEntityId(), h.x, h.y, h.z, brain.headScale(), snake.trail.env[0], brain.amp(), brain.moved, brain.bridging, brain.direct,
                brain.falling, brain.stuck, brain.retreating, brain.gaveUp(),
                brain.path == null ? "-" : brain.pathIdx + "/" + brain.path.size() + (brain.path.reached ? "" : "?"),
                brain.gridInfo(), snake.mouthOpenness(), brain.minSelfGap, brain.steps, brain.blockedSteps, snake.trail.size(),
                snake.trail.length(), snake.swallow.serverTicks());
    }
}
