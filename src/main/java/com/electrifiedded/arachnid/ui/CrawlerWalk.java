package com.electrifiedded.arachnid.ui;

import com.electrifiedded.arachnid.core.ModSounds;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.SoundCategory;
import org.lwjgl.opengl.GL11;

/**
 * One spider's crossing of the screen: it enters from an edge heading for the middle area, runs straight,
 * in an arc or meandering, and is over once it has left again (or after 20 seconds).
 */
final class CrawlerWalk {
    private enum Route { STRAIGHT, ARC, MEANDER }

    private static final Random RANDOM = new Random();
    private static final double LONGEST = 20.0, CRAWL_LOOP = 4.9;

    private final CrawlerArt art;
    private final Route route;
    private final double curl;
    private double x, y, heading, meanderClock;
    private double gait, age, soundAge;
    private boolean arrived;
    private long stamp;
    private ISound sound;

    CrawlerWalk(CrawlerArt art, int width, int height) {
        this.art = art;
        double margin = margin(width, height);
        int side = RANDOM.nextInt(4);
        double acrossX = width * (0.1 + 0.8 * RANDOM.nextDouble()), acrossY = height * (0.1 + 0.8 * RANDOM.nextDouble());
        x = side == 0 ? -margin : side == 1 ? width + margin : acrossX;
        y = side == 2 ? -margin : side == 3 ? height + margin : acrossY;
        double aimX = width * (0.25 + 0.5 * RANDOM.nextDouble()), aimY = height * (0.25 + 0.5 * RANDOM.nextDouble());
        heading = Math.atan2(aimX - x, y - aimY);
        route = RANDOM.nextBoolean() ? Route.STRAIGHT : RANDOM.nextBoolean() ? Route.ARC : Route.MEANDER;
        curl = (0.15 + 0.2 * RANDOM.nextDouble()) * (RANDOM.nextBoolean() ? 1.0 : -1.0);
        if (route == Route.ARC) heading -= 1.5 * curl;
        meanderClock = 10.0 * RANDOM.nextDouble();
        gait = RANDOM.nextDouble();
        startSound();
    }

    private double scale(int width, int height) { return 0.5 * Math.min(width, height) / art.size; }

    private double margin(int width, int height) { return 0.55 * art.size * scale(width, height); }

    /** moves and draws; false once the crossing is finished */
    boolean frame(int width, int height) {
        long now = System.nanoTime();
        double dt = stamp == 0L ? 0.0 : Math.min(0.05, (now - stamp) * 1.0E-9);
        stamp = now;
        gait += dt;
        age += dt;
        steer(dt);
        double speed = 0.8 * art.size * scale(width, height);
        x += speed * dt * Math.sin(heading);
        y -= speed * dt * Math.cos(heading);

        double margin = margin(width, height);
        boolean near = x > -margin && y > -margin && x < width + margin && y < height + margin;
        arrived |= x > 0.0 && y > 0.0 && x < width && y < height;
        if (age > LONGEST || arrived && !near) return false;
        soundAge += dt;
        if (arrived && soundAge > CRAWL_LOOP) startSound();
        draw(scale(width, height));
        return true;
    }

    private void steer(double dt) {
        if (route == Route.ARC) {
            heading += curl * dt;
        } else if (route == Route.MEANDER) {
            meanderClock += dt;
            heading += 0.9 * dt * Math.sin(0.7 * meanderClock) * Math.cos(0.31 * meanderClock + 1.0);
        }
    }

    private void startSound() {
        silence();
        sound = new PositionedSoundRecord(ModSounds.SPIDER_CRAWL().getSoundName(), SoundCategory.MASTER, 0.8F,
                0.95F + 0.2F * RANDOM.nextFloat(), false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F);
        Minecraft.getMinecraft().getSoundHandler().playSound(sound);
        soundAge = 0.0;
    }

    void silence() {
        if (sound != null) Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
        sound = null;
    }

    private void draw(double scale) {
        // stepped at 24 frames a second, with a slight twitch of the whole body
        double frameTime = Math.floor(gait * 24.0) / 24.0;
        double twitch = Math.sin(frameTime * Math.PI * 16.0);
        CrawlerLeg.Pose[] poses = art.legs.stream().map(leg -> leg.pose(frameTime, 0.1 * art.size)).toArray(CrawlerLeg.Pose[]::new);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.003F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(art.atlas);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

        GlStateManager.color(0.0F, 0.0F, 0.0F, 0.2F);
        figure(poses, x + 2.0, y + 4.0, scale, twitch);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        figure(poses, x, y, scale, twitch);

        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
    }

    /** shins under thighs under the body */
    private void figure(CrawlerLeg.Pose[] poses, double atX, double atY, double scale, double twitchDegrees) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(atX, atY, 450.0);
        GlStateManager.rotate((float) (Math.toDegrees(heading) + twitchDegrees), 0.0F, 0.0F, 1.0F);
        GlStateManager.scale((float) scale, (float) scale, 1.0F);
        GlStateManager.translate(-art.centreX, -art.centreY, 0.0);
        for (int i = 0; i < poses.length; i++) art.legs.get(i).drawShin(art, poses[i]);
        for (int i = 0; i < poses.length; i++) art.legs.get(i).drawThigh(art, poses[i]);
        art.draw(art.body);
        GlStateManager.popMatrix();
    }
}
