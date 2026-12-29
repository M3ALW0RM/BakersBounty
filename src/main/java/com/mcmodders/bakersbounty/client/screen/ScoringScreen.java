package com.mcmodders.bakersbounty.client.screen;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.client.renderer.LoafPreview;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.bakersbounty.items.ScoringPatternItem;
import com.mcmodders.bakersbounty.menu.ScoringMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nullable;

/** The slot for a scoring pattern, next to the bread as it would come out of the oven with the pattern pointed at. */
public class ScoringScreen extends AbstractContainerScreen<ScoringMenu> {

    /** Only its frame and the player's inventory are used. */
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int CHEST_INVENTORY_Y = 126;
    private static final int INVENTORY_HEIGHT = 96;
    private static final int TOP_HEIGHT = 70;
    private static final int FRAME = 4;
    private static final int BLANK_ROWS = 10;
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");

    private static final int VIEW_X = 66;
    private static final int VIEW_Y = 17;
    private static final int VIEW_WIDTH = 100;
    private static final int VIEW_HEIGHT = 52;
    private static final int VIEW_COLOR = 0xFF6E5A48;
    private static final int SHADOW = 0xFF373737;
    private static final int LIGHT = 0xFFFFFFFF;

    public ScoringScreen(ScoringMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = TOP_HEIGHT + INVENTORY_HEIGHT;
        inventoryLabelY = TOP_HEIGHT + 3;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(CHEST, leftPos, topPos, 0, 0, imageWidth, FRAME);
        for (int y = FRAME; y < TOP_HEIGHT; y += BLANK_ROWS) {
            graphics.blit(CHEST, leftPos, topPos + y, 0, FRAME, imageWidth, Math.min(BLANK_ROWS, TOP_HEIGHT - y));
        }
        graphics.blit(CHEST, leftPos, topPos + TOP_HEIGHT, 0, CHEST_INVENTORY_Y, imageWidth, INVENTORY_HEIGHT);
        graphics.blitSprite(SLOT, leftPos + ScoringMenu.PATTERN_X - 1, topPos + ScoringMenu.PATTERN_Y - 1, 18, 18);

        int x = leftPos + VIEW_X;
        int y = topPos + VIEW_Y;
        graphics.fill(x - 1, y - 1, x + VIEW_WIDTH, y + VIEW_HEIGHT, SHADOW);
        graphics.fill(x, y, x + VIEW_WIDTH + 1, y + VIEW_HEIGHT + 1, LIGHT);
        graphics.fill(x, y, x + VIEW_WIDTH, y + VIEW_HEIGHT, VIEW_COLOR);
        DoughBlockEntity dough = menu.getDough();
        if (dough != null) {
            LoafPreview.render(graphics, dough, getPreviewed(), x + VIEW_WIDTH / 2, y + VIEW_HEIGHT / 2);
        }
    }

    /** The pattern the player points at or is moving. */
    @Nullable
    private Scoring getPreviewed() {
        if (menu.getCarried().getItem() instanceof ScoringPatternItem item) {
            return item.getScoring();
        }
        return hoveredSlot != null && hoveredSlot.getItem().getItem() instanceof ScoringPatternItem item ? item.getScoring() : null;
    }
}
