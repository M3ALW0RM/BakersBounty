package com.mcmodders.bakersbounty.client.screen;

import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import com.mcmodders.bakersbounty.network.ShapeDoughPayload;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * The wheel for shaping dough in the hand. Opens while use is held: point at a shape and let go to pick it.
 * Letting go without pointing at one keeps the wheel open, so it can be clicked instead.
 */
public class ShapingWheelScreen extends Screen {

    // Clockwise from the top right. With two shapes that is right, then left
    private static final DoughShape[] SHAPES = {DoughShape.TWIST, DoughShape.FLATBREAD};

    private static final int INNER_RADIUS = 22;
    private static final int OUTER_RADIUS = 70;
    // The wheel sits a little above the middle, clear of the hearts and hotbar
    private static final int RAISED_BY = 10;
    private static final int ARC_STEPS = 48;
    private static final double GAP = 0.03;

    private static final int COLOR_IDLE = 0xB0241A12;
    private static final int COLOR_HOVERED = 0xD8805A2C;
    private static final int COLOR_DISABLED = 0x90181818;
    private static final int TEXT = 0xFFF7EAC7;
    private static final int TEXT_MUTED = 0xFFA0A0A0;
    private static final int TEXT_PROBLEM = 0xFFFF9A7A;

    private final InteractionHand hand;
    private boolean useReleased;

    public ShapingWheelScreen(InteractionHand hand) {
        super(Component.translatable("screen.bakersbounty.shaping"));
        this.hand = hand;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!(heldDough().getItem() instanceof DoughItem)) {
            onClose();
        }
    }

    private int centerY() {
        return height / 2 - RAISED_BY;
    }

    private ItemStack heldDough() {
        Player player = minecraft == null ? null : minecraft.player;
        return player == null ? ItemStack.EMPTY : player.getItemInHand(hand);
    }

    private DoughShaping.Plan plan(DoughShape shape) {
        return DoughShaping.plan(minecraft.player, heldDough(), shape);
    }

    /** The shape the mouse points at, or null in the middle of the wheel. Pointing past the rim counts. */
    @Nullable
    private DoughShape shapeAt(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - centerY();
        if (dx * dx + dy * dy < INNER_RADIUS * INNER_RADIUS) {
            return null;
        }
        double turn = Math.atan2(dx, -dy) / (2 * Math.PI);
        int index = (int) ((turn < 0 ? turn + 1 : turn) * SHAPES.length);
        return SHAPES[Math.min(index, SHAPES.length - 1)];
    }

    private void pick(@Nullable DoughShape shape) {
        if (shape != null && plan(shape).isPossible()) {
            PacketDistributor.sendToServer(new ShapeDoughPayload(hand, shape));
            onClose();
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!useReleased && minecraft.options.keyUse.matchesMouse(button)) {
            useReleased = true;
            pick(shapeAt(mouseX, mouseY));
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!useReleased && minecraft.options.keyUse.matches(keyCode, scanCode)) {
            useReleased = true;
            Window window = minecraft.getWindow();
            pick(shapeAt(minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth(),
                    minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight()));
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        pick(shapeAt(mouseX, mouseY));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No blur or dark overlay: the player is still standing in the world with dough in their hands
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!(heldDough().getItem() instanceof DoughItem dough)) {
            return;
        }

        int centerX = width / 2;
        int centerY = centerY();
        DoughShape hovered = shapeAt(mouseX, mouseY);
        double slice = 2 * Math.PI / SHAPES.length;

        for (int i = 0; i < SHAPES.length; i++) {
            DoughShape shape = SHAPES[i];
            DoughShaping.Plan plan = plan(shape);
            int color = !plan.isPossible() ? COLOR_DISABLED : shape == hovered ? COLOR_HOVERED : COLOR_IDLE;
            fillSlice(graphics, centerX, centerY, i * slice + GAP, (i + 1) * slice - GAP, color);

            double middle = (i + 0.5) * slice;
            double radius = (INNER_RADIUS + OUTER_RADIUS) / 2.0;
            int x = centerX + (int) Math.round(Math.sin(middle) * radius);
            int y = centerY - (int) Math.round(Math.cos(middle) * radius);
            drawOption(graphics, x, y, shape, plan);
        }

        graphics.renderItem(heldDough(), centerX - 8, centerY - 8);
        graphics.renderItemDecorations(font, heldDough(), centerX - 8, centerY - 8);

        int textY = centerY - OUTER_RADIUS - 26;
        if (hovered == null) {
            graphics.drawCenteredString(font, title, centerX, textY + 12, TEXT);
        } else {
            drawDetails(graphics, centerX, textY, dough, hovered, plan(hovered));
        }
    }

    private void drawOption(GuiGraphics graphics, int x, int y, DoughShape shape, DoughShaping.Plan plan) {
        graphics.pose().pushPose();
        graphics.pose().translate(x - 12, y - 18, 0);
        graphics.pose().scale(1.5F, 1.5F, 1);
        graphics.renderItem(plan.result(), 0, 0);
        graphics.renderItemDecorations(font, plan.result().copyWithCount(Math.max(1, plan.resultCount())), 0, 0);
        graphics.pose().popPose();
        graphics.drawCenteredString(font, shape.getName(), x, y + 10, plan.isPossible() ? TEXT : TEXT_MUTED);
    }

    private void drawDetails(GuiGraphics graphics, int x, int y, DoughItem dough, DoughShape shape, DoughShaping.Plan plan) {
        graphics.drawCenteredString(font, shape.getDescription(), x, y, TEXT);
        int sticks = plan.sticksPerDough();
        if (dough.getShape() == shape) {
            graphics.drawCenteredString(font, Component.translatable("screen.bakersbounty.shaping.same"), x, y + 12, TEXT_MUTED);
        } else if (!plan.isPossible() && sticks > 0) {
            graphics.drawCenteredString(font, sticks == 1
                    ? Component.translatable("screen.bakersbounty.shaping.needs_stick")
                    : Component.translatable("screen.bakersbounty.shaping.needs_sticks", sticks), x, y + 12, TEXT_PROBLEM);
        } else if (plan.sticksUsed() > 0) {
            Component cost = Component.translatable("screen.bakersbounty.shaping.uses", plan.sticksUsed(), Items.STICK.getDescription());
            graphics.drawCenteredString(font, cost, x, y + 12, TEXT_MUTED);
        }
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
