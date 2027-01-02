package com.mcmodders.foodways.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A wheel of choices that opens while use is held: point at one and let go to pick it. Letting go without pointing at
 * one keeps the wheel open, so it can be clicked instead.
 */
public abstract class WheelScreen<T> extends Screen {

    protected static final int INNER_RADIUS = 24;
    protected static final int OUTER_RADIUS = 78;
    // The wheel sits a little above the middle, clear of the hearts and hotbar
    private static final int RAISED_BY = 10;
    private static final int ARC_STEPS = 48;
    private static final double GAP = 0.03;

    private static final int COLOR_IDLE = 0xB0241A12;
    private static final int COLOR_HOVERED = 0xD8805A2C;
    private static final int COLOR_DISABLED = 0x90181818;
    protected static final int TEXT = 0xFFF7EAC7;
    protected static final int TEXT_MUTED = 0xFFA0A0A0;

    private boolean useReleased;

    protected WheelScreen(Component title) {
        super(title);
    }

    protected abstract List<T> getChoices();

    /** Whether what the wheel is about is still in the player's hand or in front of them. */
    protected abstract boolean isStillThere();

    protected boolean canPick(T choice) {
        return true;
    }

    protected abstract void onPick(T choice);

    /** Draws one choice around the middle of its slice. */
    protected abstract void drawChoice(GuiGraphics graphics, int x, int y, T choice);

    /** Draws what is in the middle of the wheel and above it. */
    protected abstract void drawDetails(GuiGraphics graphics, int centerX, int centerY, @Nullable T hovered);

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!isStillThere()) {
            onClose();
        }
    }

    private int centerY() {
        return height / 2 - RAISED_BY;
    }

    /** The choice the mouse points at, or null in the middle of the wheel. Pointing past the rim counts. */
    @Nullable
    private T choiceAt(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - centerY();
        if (dx * dx + dy * dy < INNER_RADIUS * INNER_RADIUS) {
            return null;
        }
        List<T> choices = getChoices();
        double turn = Math.atan2(dx, -dy) / (2 * Math.PI);
        int index = (int) ((turn < 0 ? turn + 1 : turn) * choices.size());
        return choices.get(Math.min(index, choices.size() - 1));
    }

    private void pick(@Nullable T choice) {
        if (choice != null && canPick(choice)) {
            onPick(choice);
            onClose();
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!useReleased && minecraft.options.keyUse.matchesMouse(button)) {
            useReleased = true;
            pick(choiceAt(mouseX, mouseY));
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!useReleased && minecraft.options.keyUse.matches(keyCode, scanCode)) {
            useReleased = true;
            Window window = minecraft.getWindow();
            pick(choiceAt(minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth(),
                    minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight()));
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        pick(choiceAt(mouseX, mouseY));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No blur or dark overlay: the player is still standing in the world
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!isStillThere()) {
            return;
        }
        int centerX = width / 2;
        int centerY = centerY();
        List<T> choices = getChoices();
        T hovered = choiceAt(mouseX, mouseY);
        double slice = 2 * Math.PI / choices.size();

        for (int i = 0; i < choices.size(); i++) {
            T choice = choices.get(i);
            int color = !canPick(choice) ? COLOR_DISABLED : choice.equals(hovered) ? COLOR_HOVERED : COLOR_IDLE;
            fillSlice(graphics, centerX, centerY, i * slice + GAP, (i + 1) * slice - GAP, color);

            double middle = (i + 0.5) * slice;
            double radius = (INNER_RADIUS + OUTER_RADIUS) / 2.0;
            drawChoice(graphics, centerX + (int) Math.round(Math.sin(middle) * radius),
                    centerY - (int) Math.round(Math.cos(middle) * radius), choice);
        }
        drawDetails(graphics, centerX, centerY, hovered);
    }

    /** Fills a ring slice. Angles are clockwise from the top, in radians. */
    private static void fillSlice(GuiGraphics graphics, int centerX, int centerY, double from, double to, int color) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= ARC_STEPS; i++) {
            double angle = from + (to - from) * i / ARC_STEPS;
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            buffer.addVertex(pose, centerX + sin * OUTER_RADIUS, centerY - cos * OUTER_RADIUS, 0).setColor(color);
            buffer.addVertex(pose, centerX + sin * INNER_RADIUS, centerY - cos * INNER_RADIUS, 0).setColor(color);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();
    }
}
