package com.mcmodders.bakersbounty.client.screen;

import com.mcmodders.bakersbounty.client.DoughOverlay;
import com.mcmodders.bakersbounty.client.screen.ShapingTarget.Choice;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import com.mcmodders.bakersbounty.dough.Rustic;
import com.mcmodders.foodways.client.WheelScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.List;

/** The wheel for shaping dough, in the hand or on a block. */
public class ShapingWheelScreen extends WheelScreen<Choice> {

    private static final int TEXT_PROBLEM = 0xFFFF9A7A;

    private final ShapingTarget target;

    public ShapingWheelScreen(ShapingTarget target) {
        super(Component.translatable("screen.bakersbounty.shaping"));
        this.target = target;
    }

    @Override
    protected List<Choice> getChoices() {
        return target.getChoices();
    }

    @Override
    protected boolean isStillThere() {
        return !target.getDough().isEmpty();
    }

    @Override
    protected boolean canPick(Choice choice) {
        return target.plan(choice).isPossible();
    }

    @Override
    protected void onPick(Choice choice) {
        target.pick(choice);
    }

    @Override
    protected void drawDetails(GuiGraphics graphics, int centerX, int centerY, @Nullable Choice hovered) {
        ItemStack dough = target.getDough();
        graphics.renderItem(dough, centerX - 8, centerY - 8);
        graphics.renderItemDecorations(font, dough, centerX - 8, centerY - 8);

        int textY = centerY - OUTER_RADIUS - 25;
        if (hovered == null) {
            graphics.drawCenteredString(font, Component.translatable(Rustic.is(dough)
                    ? "screen.bakersbounty.shaping.rustic" : "screen.bakersbounty.shaping.smooth"), centerX, textY + 12, TEXT);
        } else {
            drawPlan(graphics, centerX, textY, hovered, target.plan(hovered));
        }
    }

    @Override
    protected void drawChoice(GuiGraphics graphics, int x, int y, Choice choice) {
        DoughShaping.Plan plan = target.plan(choice);
        graphics.pose().pushPose();
        graphics.pose().translate(x - 12, y - 18, 0);
        graphics.pose().scale(1.5F, 1.5F, 1);
        graphics.renderItem(plan.result(), 0, 0);
        graphics.renderItemDecorations(font, plan.result().copyWithCount(Math.max(1, plan.resultCount())), 0, 0);
        graphics.pose().popPose();
        graphics.drawCenteredString(font, choice.getName(), x, y + 10, plan.isPossible() ? TEXT : TEXT_MUTED);
    }

    private void drawPlan(GuiGraphics graphics, int x, int y, Choice choice, DoughShaping.Plan plan) {
        graphics.drawCenteredString(font, nameBread(plan.result()), x, y, TEXT);
        int sticks = plan.sticksPerDough();
        if (target.isCurrent(choice)) {
            graphics.drawCenteredString(font, Component.translatable("screen.bakersbounty.shaping.same"), x, y + 12, TEXT_MUTED);
        } else if (DoughShaping.needsStarter(target.getDough(), choice.shape())) {
            graphics.drawCenteredString(font, Component.translatable("screen.bakersbounty.shaping.needs_starter"), x, y + 12, TEXT_PROBLEM);
        } else if (!plan.isPossible() && sticks == 0) {
            graphics.drawCenteredString(font, choice.getHalves() > 2
                    ? Component.translatable("screen.bakersbounty.shaping.uneven", choice.getHalves() / 2)
                    : Component.translatable("screen.bakersbounty.shaping.uneven_buns"), x, y + 12, TEXT_PROBLEM);
        } else if (!plan.isPossible()) {
            graphics.drawCenteredString(font, sticks == 1
                    ? Component.translatable("screen.bakersbounty.shaping.needs_stick")
                    : Component.translatable("screen.bakersbounty.shaping.needs_sticks", sticks), x, y + 12, TEXT_PROBLEM);
        } else if (plan.sticksUsed() > 0) {
            Component cost = Component.translatable("screen.bakersbounty.shaping.uses", plan.sticksUsed(), Items.STICK.getDescription());
            graphics.drawCenteredString(font, cost, x, y + 12, TEXT_MUTED);
        }
    }

    /** The name of the bread baked from this dough, or of the dough if it is a ball. Asks the recipe, so it is always right. */
    private Component nameBread(ItemStack dough) {
        return DoughOverlay.bake(minecraft.level, dough)
                .map(ItemStack::getHoverName)
                .orElse(dough.getHoverName());
    }
}
