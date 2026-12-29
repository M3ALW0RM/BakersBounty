package com.mcmodders.bakersbounty.client.screen;

import com.mcmodders.bakersbounty.client.screen.ShapingTarget.Choice;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import com.mcmodders.bakersbounty.dough.Rustic;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.registry.ModRecipes;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.stream.Stream;

/**
 * The wheel for shaping dough, in the hand or on a block. Opens while use is held: point at a shape and let go to pick it.
 * Letting go without pointing at one keeps the wheel open, so it can be clicked instead.
 */
public class ShapingWheelScreen extends Screen {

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

    private final ShapingTarget target;
    private boolean useReleased;

    public ShapingWheelScreen(ShapingTarget target) {
        super(Component.translatable("screen.bakersbounty.shaping"));
        this.target = target;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (target.getDough().isEmpty()) {
            onClose();
        }
    }

    private int centerY() {
        return height / 2 - RAISED_BY;
    }

    /** The choice the mouse points at, or null in the middle of the wheel. Pointing past the rim counts. */
    @Nullable
    private Choice choiceAt(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - centerY();
        if (dx * dx + dy * dy < INNER_RADIUS * INNER_RADIUS) {
            return null;
        }
        List<Choice> choices = target.getChoices();
        double turn = Math.atan2(dx, -dy) / (2 * Math.PI);
        int index = (int) ((turn < 0 ? turn + 1 : turn) * choices.size());
        return choices.get(Math.min(index, choices.size() - 1));
    }

    private void pick(@Nullable Choice choice) {
        if (choice != null && target.plan(choice).isPossible()) {
            target.pick(choice);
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
        // No blur or dark overlay: the player is still standing in the world with dough in their hands
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        ItemStack dough = target.getDough();
        if (dough.isEmpty()) {
            return;
        }

        int centerX = width / 2;
        int centerY = centerY();
        List<Choice> choices = target.getChoices();
        Choice hovered = choiceAt(mouseX, mouseY);
        double slice = 2 * Math.PI / choices.size();

        for (int i = 0; i < choices.size(); i++) {
            Choice choice = choices.get(i);
            DoughShaping.Plan plan = target.plan(choice);
            int color = !plan.isPossible() ? COLOR_DISABLED : choice.equals(hovered) ? COLOR_HOVERED : COLOR_IDLE;
            fillSlice(graphics, centerX, centerY, i * slice + GAP, (i + 1) * slice - GAP, color);

            double middle = (i + 0.5) * slice;
            double radius = (INNER_RADIUS + OUTER_RADIUS) / 2.0;
            int x = centerX + (int) Math.round(Math.sin(middle) * radius);
            int y = centerY - (int) Math.round(Math.cos(middle) * radius);
            drawOption(graphics, x, y, choice, plan);
        }

        graphics.renderItem(dough, centerX - 8, centerY - 8);
        graphics.renderItemDecorations(font, dough, centerX - 8, centerY - 8);

        int textY = centerY - OUTER_RADIUS - 26;
        if (hovered == null) {
            graphics.drawCenteredString(font, Component.translatable(Rustic.is(dough)
                    ? "screen.bakersbounty.shaping.rustic" : "screen.bakersbounty.shaping.smooth"), centerX, textY + 12, TEXT);
        } else {
            drawDetails(graphics, centerX, textY, hovered, target.plan(hovered));
        }
    }

    private void drawOption(GuiGraphics graphics, int x, int y, Choice choice, DoughShaping.Plan plan) {
        graphics.pose().pushPose();
        graphics.pose().translate(x - 12, y - 18, 0);
        graphics.pose().scale(1.5F, 1.5F, 1);
        graphics.renderItem(plan.result(), 0, 0);
        graphics.renderItemDecorations(font, plan.result().copyWithCount(Math.max(1, plan.resultCount())), 0, 0);
        graphics.pose().popPose();
        graphics.drawCenteredString(font, choice.getName(), x, y + 10, plan.isPossible() ? TEXT : TEXT_MUTED);
    }

    private void drawDetails(GuiGraphics graphics, int x, int y, Choice choice, DoughShaping.Plan plan) {
        graphics.drawCenteredString(font, describeBread(plan.result()), x, y, TEXT);
        int sticks = plan.sticksPerDough();
        if (target.isCurrent(choice)) {
            graphics.drawCenteredString(font, Component.translatable("screen.bakersbounty.shaping.same"), x, y + 12, TEXT_MUTED);
        } else if (!plan.isPossible() && sticks == 0) {
            graphics.drawCenteredString(font, Component.translatable("screen.bakersbounty.shaping.uneven", choice.getBalls()), x, y + 12, TEXT_PROBLEM);
        } else if (!plan.isPossible()) {
            graphics.drawCenteredString(font, sticks == 1
                    ? Component.translatable("screen.bakersbounty.shaping.needs_stick")
                    : Component.translatable("screen.bakersbounty.shaping.needs_sticks", sticks), x, y + 12, TEXT_PROBLEM);
        } else if (plan.sticksUsed() > 0) {
            Component cost = Component.translatable("screen.bakersbounty.shaping.uses", plan.sticksUsed(), Items.STICK.getDescription());
            graphics.drawCenteredString(font, cost, x, y + 12, TEXT_MUTED);
        } else if (choice.shape() != DoughShape.BALL) {
            graphics.drawCenteredString(font, choice.shape().getBakingPlace(), x, y + 12, TEXT_MUTED);
        }
    }

    /** What the bread baked from this dough does for the player. Asks the recipe, so it is always right. */
    private Component describeBread(ItemStack dough) {
        SingleRecipeInput input = new SingleRecipeInput(dough);
        return Stream.<RecipeType<? extends AbstractCookingRecipe>>of(RecipeType.CAMPFIRE_COOKING, ModRecipes.OVEN_BAKING_TYPE.get())
                .flatMap(type -> minecraft.level.getRecipeManager().getRecipeFor(type, input, minecraft.level).stream())
                .findFirst()
                .map(recipe -> recipe.value().assemble(input, minecraft.level.registryAccess()).get(DataComponents.FOOD))
                .map(BreadItem::describe)
                .orElse(Component.translatable("screen.bakersbounty.shaping.unshaped"));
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
