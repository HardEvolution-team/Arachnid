package com.electrifiedded.arachnid.serpent;

import javax.annotation.Nullable;
import org.joml.Vector3d;

/** Where the titanoboa goes when it hunts nobody: wander to a random point, lie still, repeat. */
final class SerpentWander {
    private final TitanoboaEntity snake;
    private Vector3d wander;
    private int wanderFor;
    private int rest;
    private long seenGiveUp;

    SerpentWander(TitanoboaEntity snake) { this.snake = snake; }

    /** the brain dropped an unreachable goal: pick a fresh one at once, once per give-up */
    void gaveUp(long until) {
        if (until == seenGiveUp) return;
        seenGiveUp = until;
        wander = null;
        rest = 0;
    }

    void forget() { wander = null; }

    void rest(int ticks) { rest = ticks; }

    /** @return the point to crawl to, or null to stay (or while the brain follows a target) */
    @Nullable
    Vector3d tick(boolean hasTarget, boolean gaveUp, boolean gulping, @Nullable Vector3d debugGoal) {
        if (hasTarget) {
            rest = 0;
            return null;
        }
        Vector3d goal = null;
        if (rest <= 0 && !gulping) {
            Vector3d head = snake.snout();
            if (wander == null || head.distance(wander) < 3.0 || --wanderFor <= 0) {
                if (wander != null && head.distance(wander) < 3.0) {
                    rest = 80 + snake.getRNG().nextInt(240);
                    wander = null;
                } else {
                    double a = snake.getRNG().nextDouble() * Math.PI * 2.0;
                    double d = 18.0 + snake.getRNG().nextDouble() * 22.0;
                    wander = new Vector3d(head.x + Math.cos(a) * d, head.y, head.z + Math.sin(a) * d);
                    wanderFor = 400;
                }
            }
            goal = wander;
        } else if (rest > 0) {
            rest--;
        }
        if (debugGoal != null && !gaveUp) {
            goal = snake.snout().distance(debugGoal) > 2.0 ? debugGoal : null;
            rest = 0;
        }
        return goal;
    }
}
