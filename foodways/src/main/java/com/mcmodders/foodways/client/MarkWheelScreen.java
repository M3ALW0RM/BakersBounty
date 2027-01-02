package com.mcmodders.foodways.client;

import com.mcmodders.foodways.feast.BeaterItem;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.feast.Mark;
import com.mcmodders.foodways.feast.PickMarkPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mcmodders.foodways.Foodways;

import javax.annotation.Nullable;
import java.util.List;

/** Picks what the beater marks. */
public class MarkWheelScreen extends WheelScreen<Mark> {

    private static final List<Mark> MARKS = List.of(Mark.values());
    private static final int ICON = 24;

    private final InteractionHand hand;

    private MarkWheelScreen(InteractionHand hand) {
        super(Component.translatable("screen.foodways.marks"));
        this.hand = hand;
    }

    public static void open(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new MarkWheelScreen(hand));
    }

    private ItemStack getBeater() {
        return minecraft.player.getItemInHand(hand);
    }

    @Override
    protected List<Mark> getChoices() {
        return MARKS;
    }

    @Override
    protected boolean isStillThere() {
        return getBeater().is(Feasts.BEATER);
    }

    @Override
    protected void onPick(Mark mark) {
        PacketDistributor.sendToServer(new PickMarkPayload(hand == InteractionHand.OFF_HAND, mark));
    }

    @Override
    protected void drawChoice(GuiGraphics graphics, int x, int y, Mark mark) {
        ResourceLocation icon = Foodways.id("textures/gui/mark/" + mark.getSerializedName() + ".png");
        graphics.blit(icon, x - ICON / 2, y - 18, ICON, ICON, 0, 0, 16, 16, 16, 16);
        graphics.drawCenteredString(font, mark.getName(), x, y + 10, TEXT);
    }

    @Override
    protected void drawDetails(GuiGraphics graphics, int centerX, int centerY, @Nullable Mark hovered) {
        graphics.renderItem(getBeater(), centerX - 8, centerY - 8);
        graphics.drawCenteredString(font, (hovered == null ? BeaterItem.getMark(getBeater()) : hovered).getName(), centerX, centerY - OUTER_RADIUS - 13, TEXT);
    }
}
