package com.electrifiedded.arachnid.serpent.render;

import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** What a swallowed player sees and hears: the view from {@link BellyViewpoint}, red dusk, heartbeat, gurgle. */
public final class BellyCamera {
    private static final int STALL_TICKS = 100, BLOOD_RED = 0x3A0000;
    private static final EnumSet<RenderGameOverlayEvent.ElementType> HIDDEN = EnumSet.of(
            RenderGameOverlayEvent.ElementType.HOTBAR, RenderGameOverlayEvent.ElementType.CROSSHAIRS,
            RenderGameOverlayEvent.ElementType.HEALTH, RenderGameOverlayEvent.ElementType.FOOD,
            RenderGameOverlayEvent.ElementType.ARMOR, RenderGameOverlayEvent.ElementType.AIR,
            RenderGameOverlayEvent.ElementType.EXPERIENCE, RenderGameOverlayEvent.ElementType.JUMPBAR,
            RenderGameOverlayEvent.ElementType.HEALTHMOUNT);

    /** state of one swallowing, from the first tick to release or death */
    private static final class Ordeal {
        final TitanoboaEntity snake;
        final BellyViewpoint eye;
        final int previousPerspective;
        final ISound gurgle;
        int time = -1, stalled, untilBeat = 5;
        double progress;

        Ordeal(Minecraft mc, TitanoboaEntity snake) {
            this.snake = snake;
            this.eye = new BellyViewpoint(mc.world);
            this.previousPerspective = mc.gameSettings.thirdPersonView;
            this.gurgle = sound(ModSounds.SNAKE_DIGEST().getSoundName(), SoundCategory.HOSTILE, 1.0F, 1.0F, true);
            mc.gameSettings.thirdPersonView = 0;
            eye.follow(snake, Math.max(0, snake.swallow.progress()), true);
            mc.getSoundHandler().playSound(gurgle);
            TextComponentTranslation message = new TextComponentTranslation("arachnid.digest.start");
            message.getStyle().setColor(TextFormatting.DARK_RED).setItalic(true);
            mc.ingameGUI.setOverlayMessage(message, false);
        }

        void tick(Minecraft mc) {
            int now = snake.swallow.progress();
            if (now == time && ++stalled > STALL_TICKS) {
                // the server stopped digesting: give back the player's own view rather than a frozen one
                if (mc.getRenderViewEntity() == eye) mc.setRenderViewEntity(mc.player);
                return;
            }
            if (mc.getRenderViewEntity() != eye) mc.setRenderViewEntity(eye);
            if (now != time) {
                stalled = 0;
                eye.follow(snake, now, false);
                time = now;
            }
            progress = Math.min(1.0, now / (double) snake.swallow.duration());
            heartbeat(mc);
        }

        /** the heart slows and deepens, and stops near the end */
        private void heartbeat(Minecraft mc) {
            if (progress >= 0.93 || --untilBeat > 0) return;
            mc.getSoundHandler().playSound(sound(ModSounds.HEARTBEAT().getSoundName(), SoundCategory.MASTER, 0.9F,
                    (float) (0.9 - 0.4 * progress), false));
            untilBeat = 13 + (int) (30.0 * progress * progress);
        }

        void release(Minecraft mc) {
            mc.getSoundHandler().stopSound(gurgle);
            mc.gameSettings.thirdPersonView = previousPerspective;
        }
    }

    private static Ordeal ordeal;

    private BellyCamera() {}

    public static boolean active() { return ordeal != null; }

    private static ISound sound(net.minecraft.util.ResourceLocation name, SoundCategory category, float volume, float pitch, boolean repeat) {
        return new PositionedSoundRecord(name, category, volume, pitch, repeat, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F);
    }

    private static TitanoboaEntity swallowing(EntityPlayer player) {
        Entity mount = player.getRidingEntity();
        if (!(mount instanceof TitanoboaEntity)) return null;
        TitanoboaEntity snake = (TitanoboaEntity) mount;
        return snake.swallow.progress() >= 0 ? snake : null;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        TitanoboaEntity snake = null;
        if (player != null && mc.world != null && !player.isDead && player.getHealth() > 0.0F) snake = swallowing(player);
        if (snake != null && (snake.isDead || snake.world != mc.world)) snake = null;

        if (ordeal != null && ordeal.snake != snake) {
            ordeal.release(mc);
            ordeal = null;
        }
        if (snake != null) {
            if (ordeal == null) ordeal = new Ordeal(mc, snake);
            ordeal.tick(mc);
        } else if (player != null && mc.getRenderViewEntity() instanceof BellyViewpoint) {
            mc.setRenderViewEntity(player);
        }
    }

    @SubscribeEvent
    public static void hideHud(RenderGameOverlayEvent.Pre event) {
        if (ordeal != null && HIDDEN.contains(event.getType())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tint(RenderGameOverlayEvent.Post event) {
        if (ordeal == null || event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        ScaledResolution screen = event.getResolution();
        int width = screen.getScaledWidth(), height = screen.getScaledHeight();
        double progress = ordeal.progress;
        double throb = ordeal.untilBeat > 0 ? 0.06 * Math.max(0.0, 1.0 - ordeal.untilBeat / 4.0) : 0.0;
        Gui.drawRect(0, 0, width, height, argb(Math.min(0.6, 0.12 + 0.3 * progress + throb), BLOOD_RED));
        vignette(width, height, (int) (18.0 + 30.0 * progress));
        EntityPlayer player = Minecraft.getMinecraft().player;
        double blackout = player == null || player.getHealth() <= 0.0F ? 0.0 : MathHelper.clamp((progress - 0.85) / 0.15, 0.0, 1.0);
        if (blackout > 0.0) Gui.drawRect(0, 0, width, height, argb(blackout, 0));
    }

    private static int argb(double alpha, int rgb) { return (int) (255.0 * alpha) << 24 | rgb; }

    /** eight nested translucent frames, darkest at the very edge where all of them overlap */
    private static void vignette(int width, int height, int alpha) {
        int shade = alpha << 24;
        for (int ring = 1; ring <= 8; ring++) {
            int depth = (int) (0.05 * ring * Math.min(width, height)) / 3;
            Gui.drawRect(0, 0, width, depth, shade);
            Gui.drawRect(0, height - depth, width, height, shade);
            Gui.drawRect(0, 0, depth, height, shade);
            Gui.drawRect(width - depth, 0, width, height, shade);
        }
    }

    @SubscribeEvent
    public static void hideHand(RenderHandEvent event) {
        if (ordeal != null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hidePlayer(RenderPlayerEvent.Pre event) {
        if (swallowing(event.getEntityPlayer()) != null) event.setCanceled(true);
    }
}
