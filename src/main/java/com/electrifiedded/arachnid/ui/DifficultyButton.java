package com.electrifiedded.arachnid.ui;

import com.electrifiedded.arachnid.core.ArachnidConfig;
import java.util.Locale;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** "ARACHNID Difficulty" cycle button on the Create World screen; the choice is written to the config on Create. */
public final class DifficultyButton {
    private static final int ID = 0x4A7AC;
    private static ArachnidConfig.Mode choice = ArachnidConfig.Mode.BALANCED;
    private static GuiScreen forScreen;

    @SubscribeEvent
    public static void init(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.getGui() instanceof GuiCreateWorld)) return;
        if (e.getGui() != forScreen) {
            forScreen = e.getGui();
            choice = ArachnidConfig.Mode.BALANCED;
        }
        GuiScreen s = e.getGui();
        GuiButton b = new GuiButton(ID, s.width / 2 - 75, 147, 150, 20, label());
        e.getButtonList().add(b);
        place(e.getButtonList());
    }

    @SubscribeEvent
    public static void draw(GuiScreenEvent.DrawScreenEvent.Pre e) {
        if (e.getGui() instanceof GuiCreateWorld) place(buttons(e.getGui()));
    }

    @SubscribeEvent
    public static void drawPost(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (!(e.getGui() instanceof GuiCreateWorld)) return;
        for (GuiButton b : buttons(e.getGui()))
            if (b.id == ID && b.visible && b.isMouseOver())
                e.getGui().drawHoveringText(I18n.format("arachnid.mode." + choice.name().toLowerCase(Locale.ROOT) + ".info"), e.getMouseX(), e.getMouseY());
    }

    @SubscribeEvent
    public static void action(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (!(e.getGui() instanceof GuiCreateWorld)) return;
        GuiButton b = e.getButton();
        if (b.id == ID) {
            choice = ArachnidConfig.Mode.values()[(choice.ordinal() + 1) % ArachnidConfig.Mode.values().length];
            b.displayString = label();
        } else if (b.id == 0) { // "Create New World"
            ArachnidConfig.setMode(choice);
            org.apache.logging.log4j.LogManager.getLogger("arachnid").info("[ARACHNID] difficulty for this new world: {}", choice);
        }
    }

    /** Only show it on the simple page (game mode button visible); the "More World Options" page reuses that space. */
    private static void place(java.util.List<GuiButton> list) {
        GuiButton mode = null, mine = null;
        for (GuiButton b : list) {
            if (b.id == 2) mode = b;
            if (b.id == ID) mine = b;
        }
        if (mine == null) return;
        mine.visible = mine.enabled = mode != null && mode.visible;
        if (mode != null) { mine.x = mode.x; mine.y = mode.y + 46; mine.width = mode.width; }
    }

    private static java.util.List<GuiButton> buttons(GuiScreen s) {
        return Access.list(s);
    }

    private static String label() {
        return I18n.format("arachnid.mode") + ": " + I18n.format("arachnid.mode." + choice.name().toLowerCase(Locale.ROOT));
    }

    static final class Access {
        private static java.lang.reflect.Field f;
        @SuppressWarnings("unchecked")
        static java.util.List<GuiButton> list(GuiScreen s) {
            try {
                if (f == null) {
                    f = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(GuiScreen.class, "buttonList", "field_146292_n");
                }
                return (java.util.List<GuiButton>) f.get(s);
            } catch (Exception ex) {
                return java.util.Collections.emptyList();
            }
        }
    }

    private DifficultyButton() {}
}
