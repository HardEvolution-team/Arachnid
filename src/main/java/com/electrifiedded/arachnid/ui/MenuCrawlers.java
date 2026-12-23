package com.electrifiedded.arachnid.ui;

import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Little 2D spiders that sometimes crawl across menu screens. */
public final class MenuCrawlers {
    private static final double CHANCE_PER_SECOND =
            System.getenv("ARACHNID_CRAWL_TEST") != null || Boolean.getBoolean("arachnid.crawlTest") ? 1.0 : 0.05;
    private static final Random RANDOM = new Random();
    private static CrawlerWalk walk;
    private static int ticks;

    private MenuCrawlers() {}

    private static boolean isMenu(GuiScreen screen) {
        return screen != null && !(screen instanceof GuiContainer) && !(screen instanceof GuiChat);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!isMenu(Minecraft.getMinecraft().currentScreen)) {
            end();
            ticks = 0;
        } else if (walk == null && ++ticks >= 20) {
            ticks = 0;
            if (RANDOM.nextDouble() < CHANCE_PER_SECOND) forceStart();
        }
    }

    @SubscribeEvent
    public static void onRender(GuiScreenEvent.DrawScreenEvent.Post event) {
        GuiScreen screen = event.getGui();
        if (walk != null && isMenu(screen) && !walk.frame(screen.width, screen.height)) end();
    }

    public static void forceStart() {
        List<CrawlerArt> art = CrawlerArt.all();
        if (walk != null || art.isEmpty()) return;
        ScaledResolution screen = new ScaledResolution(Minecraft.getMinecraft());
        walk = new CrawlerWalk(art.get(RANDOM.nextInt(art.size())), screen.getScaledWidth(), screen.getScaledHeight());
    }

    private static void end() {
        if (walk == null) return;
        walk.silence();
        walk = null;
    }
}
