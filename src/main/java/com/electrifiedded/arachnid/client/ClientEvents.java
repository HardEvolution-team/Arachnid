package com.electrifiedded.arachnid.client;

import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Camera trauma from heavy footsteps, and the player's heartbeat while a threatening spider is close. */
public final class ClientEvents {
    private static final double HEAR_RANGE = 20.0, PANIC_RANGE = 7.0, MAX_SHAKE = 3.0;
    private static final Tremor TREMOR = new Tremor();
    private int untilBeat;

    public static void addShake(double amount) { TREMOR.kick(amount); }

    /** strength of the current shake; loses 98% per second */
    private static final class Tremor {
        private double strength;
        private long stamp = System.nanoTime();

        void kick(double amount) {
            strength = Math.max(strength, Math.min(MAX_SHAKE, amount));
        }

        double sample() {
            long now = System.nanoTime();
            strength *= Math.pow(0.02, Math.min(0.1, (now - stamp) * 1.0E-9));
            stamp = now;
            return strength < 0.01 ? 0.0 : strength;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isGamePaused() || mc.world == null || !canHear(mc.player)) return;
        if (untilBeat > 0) {
            untilBeat--;
            return;
        }
        double distance = nearestThreat(mc.player);
        if (distance > HEAR_RANGE) {
            untilBeat = 9;
            return;
        }
        float volume = (float) (0.35 + 0.55 * (1.0 - distance / HEAR_RANGE));
        mc.getSoundHandler().playSound(new PositionedSoundRecord(
                (distance < PANIC_RANGE ? ModSounds.HEARTBEAT_FAST() : ModSounds.HEARTBEAT()).getSoundName(),
                SoundCategory.PLAYERS, volume, 1.0F, false, 0, ISound.AttenuationType.NONE, 0, 0, 0));
        untilBeat = 39;
    }

    private static boolean canHear(EntityPlayer player) {
        return player != null && player.isEntityAlive() && !player.isSpectator();
    }

    private static double nearestThreat(EntityPlayer player) {
        return player.world
                .getEntitiesWithinAABB(AbstractArachnid.class, player.getEntityBoundingBox().grow(HEAR_RANGE + 4.0))
                .stream()
                .filter(AbstractArachnid::isThreatening)
                .mapToDouble(player::getDistance)
                .min()
                .orElse(Double.MAX_VALUE);
    }

    @SubscribeEvent
    public void onCamera(EntityViewRenderEvent.CameraSetup event) {
        double s = TREMOR.sample();
        if (s == 0.0) return;
        event.setPitch(event.getPitch() + jitter(s));
        event.setYaw(event.getYaw() + jitter(s));
        event.setRoll(event.getRoll() + jitter(0.6 * s));
    }

    private static float jitter(double span) { return (float) ((Math.random() - 0.5) * span); }
}
