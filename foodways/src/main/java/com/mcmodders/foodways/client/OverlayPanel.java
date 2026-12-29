package com.mcmodders.foodways.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The text by the crosshair that says what something in the world would do. */
public final class OverlayPanel {

    // Clear of the block itself, and of the messages above the hotbar
    private static final int ABOVE_CROSSHAIR = 22;
    private static final int BELOW_CROSSHAIR = 26;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 3;
    private static final int BACKGROUND = 0x90100C08;
    private static final int BAR_WIDTH = 42;
    private static final int BAR_GAP = 5;
    private static final int BAR_EMPTY = 0xFF3B2F24;
    private static final int BAR_FILLED = 0xFFE8B65A;

    private OverlayPanel() {
    }

    /** Whether the player can be shown one now. */
    public static boolean isAvailable(Minecraft minecraft) {
        return !minecraft.options.hideGui && minecraft.screen == null && minecraft.player != null && !minecraft.player.isSpectator();
    }

    public static void draw(GuiGraphics graphics, List<Component> lines) {
        draw(graphics, lines, -ABOVE_CROSSHAIR - lines.size() * LINE_HEIGHT, -1, 0);
    }

    /** Under the crosshair, for things that are worth watching. */
    public static void drawBelow(GuiGraphics graphics, List<Component> lines) {
        drawBelow(graphics, lines, -1, 0);
    }

    /** With a bar next to one of the lines, filled from 0 to 1. */
    public static void drawBelow(GuiGraphics graphics, List<Component> lines, int barLine, float progress) {
        draw(graphics, lines, BELOW_CROSSHAIR, barLine, progress);
    }

    private static void draw(GuiGraphics graphics, List<Component> lines, int offset, int barLine, float progress) {
        if (lines.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int width = lines.stream().mapToInt(minecraft.font::width).max().orElse(0);
        if (barLine >= 0) {
            width = Math.max(width, minecraft.font.width(lines.get(barLine)) + BAR_GAP + BAR_WIDTH);
        }
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + offset;
        graphics.fill(x - width / 2 - PADDING, y - PADDING, x + width / 2 + PADDING, y + lines.size() * LINE_HEIGHT + PADDING - 1, BACKGROUND);
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (i == barLine) {
                int left = x - (minecraft.font.width(line) + BAR_GAP + BAR_WIDTH) / 2;
                graphics.drawString(minecraft.font, line, left, y, 0xFFFFFFFF);
                drawBar(graphics, left + minecraft.font.width(line) + BAR_GAP, y + 1, progress);
            } else {
                graphics.drawCenteredString(minecraft.font, line, x, y, 0xFFFFFFFF);
            }
            y += LINE_HEIGHT;
        }
    }

    private static void drawBar(GuiGraphics graphics, int x, int y, float progress) {
        int filled = Math.round((BAR_WIDTH - 2) * Math.clamp(progress, 0F, 1F));
        graphics.fill(x, y, x + BAR_WIDTH, y + 6, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + 5, BAR_EMPTY);
        graphics.fill(x + 1, y + 1, x + 1 + filled, y + 5, BAR_FILLED);
    }
}
