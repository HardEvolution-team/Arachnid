package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.core.ModSounds;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundEvent;
import org.joml.Vector3d;

/** Server side of the mouth: how far it is open, the gulp pause, and the hiss / strike / rattle cues. */
final class SerpentJaw {
    private static final double OPEN_RANGE = 9.0;
    private static final int GULP_TICKS = 45;

    private final TitanoboaEntity snake;
    private double open;
    private int gulp;
    private int hissCooldown, strikeCooldown;
    private int rattleCooldown = 40;

    SerpentJaw(TitanoboaEntity snake) { this.snake = snake; }

    boolean gulping() { return gulp > 0; }

    void startGulp() { gulp = GULP_TICKS; }

    double openness() { return open; }

    /** @return true when the mouth is open enough to take the target */
    boolean tick(@Nullable EntityPlayer target, @Nullable Vector3d aim) {
        boolean wantOpen = target != null && snake.snout().distance(aim) < OPEN_RANGE && snake.brain.headScale() > 0.55;
        if (gulp > 0) {
            gulp--;
            wantOpen = gulp > 25;
        }
        double before = open;
        open += Math.max(-0.08, Math.min(0.14, (wantOpen ? 1 : 0) - open));
        if (before < 0.05 && open >= 0.05 && hissCooldown <= 0) {
            cue(ModSounds.SNAKE_HISS(), 3.0F, 0.6F, 0.1F);
            hissCooldown = 60;
        }
        if (hissCooldown > 0) hissCooldown--;
        if (target != null && open > 0.7 && strikeCooldown <= 0 && snake.snout().distance(aim) < 5.0) {
            cue(ModSounds.SNAKE_STRIKE(), 3.0F, 0.75F, 0.1F);
            strikeCooldown = 60;
        }
        if (strikeCooldown > 0) strikeCooldown--;
        if (target != null && open < 0.05 && rattleCooldown-- <= 0 && snake.snout().distance(aim) < 24.0) {
            cue(ModSounds.SNAKE_RATTLE(), 2.5F, 0.6F, 0.15F);
            rattleCooldown = 160 + snake.getRNG().nextInt(160);
        }
        snake.getDataManager().set(TitanoboaEntity.D_MOUTH, (float) open);
        return target != null && open > 0.55;
    }

    private void cue(SoundEvent sound, float volume, float pitch, float spread) {
        snake.playSound(sound, volume, pitch + snake.getRNG().nextFloat() * spread);
    }
}
