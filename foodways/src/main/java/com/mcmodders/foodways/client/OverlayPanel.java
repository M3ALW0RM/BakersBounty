package com.mcmodders.foodways.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The text above the crosshair that says what something in the world would do. */
public final class OverlayPanel {

    // Clear of the block itself, and of the messages above the hotbar
    private static final int ABOVE_CROSSHAIR = 22;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 3;
    private static final int BACKGROUND = 0x90100C08;

    private OverlayPanel() {
    }

    /** Whether the player can be shown one now. */
    public static boolean isAvailable(Minecraft minecraft) {
        return !minecraft.options.hideGui && minecraft.screen == null && minecraft.player != null && !minecraft.player.isSpectator();
    }

    public static void draw(GuiGraphics graphics, List<Component> lines) {
        if (lines.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int width = lines.stream().mapToInt(minecraft.font::width).max().orElse(0);
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 - ABOVE_CROSSHAIR - lines.size() * LINE_HEIGHT;
        graphics.fill(x - width / 2 - PADDING, y - PADDING, x + width / 2 + PADDING, y + lines.size() * LINE_HEIGHT + PADDING - 1, BACKGROUND);
        for (Component line : lines) {
            graphics.drawCenteredString(minecraft.font, line, x, y, 0xFFFFFFFF);
            y += LINE_HEIGHT;
        }
    }
}
