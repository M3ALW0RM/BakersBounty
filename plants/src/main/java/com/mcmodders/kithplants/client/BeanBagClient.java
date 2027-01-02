package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.BagContents;
import com.mcmodders.kithplants.bean.BeanBagItem;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mcmodders.kithplants.bean.TakeBeansPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;

/** Shows the beans in a bag under the mouse. Scrolling picks a kind, and using takes it out, as with the bundle of later versions of Minecraft. */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class BeanBagClient {

    private static final int NONE = -1;
    private static final int FIRST_HOTBAR_SLOT = 36;

    /** The bag that a kind is picked in. */
    @Nullable
    private static Slot slot;
    private static int picked = NONE;

    @SubscribeEvent
    public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(BagContents.class, Image::new);
    }

    /** The bag under the mouse, or null. Another one starts with nothing picked. */
    @Nullable
    private static Slot getBag(Screen screen) {
        Slot under = screen instanceof AbstractContainerScreen<?> container ? container.getSlotUnderMouse() : null;
        if (under != null && !(under.getItem().getItem() instanceof BeanBagItem)) {
            under = null;
        }
        if (under != slot || under != null && picked >= BeanBagItem.getContents(under.getItem()).kinds().size()) {
            slot = under;
            picked = NONE;
        }
        return under;
    }

    /** One past the last is nothing, which draws by chance. */
    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        Slot bag = getBag(event.getScreen());
        int kinds = bag == null ? 0 : BeanBagItem.getContents(bag.getItem()).kinds().size();
        if (kinds > 0 && event.getScrollDeltaY() != 0) {
            picked = Math.floorMod(picked + 1 - (int) Math.signum(event.getScrollDeltaY()), kinds + 1) - 1;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Slot bag = getBag(event.getScreen());
        if (bag == null || picked == NONE || event.getButton() != InputConstants.MOUSE_BUTTON_RIGHT
                || !(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !screen.getMenu().getCarried().isEmpty()) {
            return;
        }
        Minecraft minecraft = event.getScreen().getMinecraft();
        BagContents.Kind kind = BeanBagItem.getContents(bag.getItem()).kinds().get(picked);
        if (screen instanceof CreativeModeInventoryScreen) {
            // There the client has the last word, and its slots are numbered differently
            if (!(bag.container instanceof Inventory)) {
                return;
            }
            TakeBeansPayload.take(minecraft.player, screen.getMenu(), bag, kind.bean());
            int index = bag.getSlotIndex();
            minecraft.gameMode.handleCreativeModeItemAdd(bag.getItem(), index < Inventory.getSelectionSize() ? FIRST_HOTBAR_SLOT + index : index);
        } else {
            PacketDistributor.sendToServer(new TakeBeansPayload(screen.getMenu().containerId, bag.index, kind.bean()));
            TakeBeansPayload.take(minecraft.player, screen.getMenu(), bag, kind.bean());
        }
        picked = NONE;
        event.setCanceled(true);
    }

    /** The picked kind is described like a bean by itself. */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BeanBagItem) || slot == null || slot.getItem() != stack) {
            return;
        }
        List<BagContents.Kind> kinds = BeanBagItem.getContents(stack).kinds();
        if (picked >= 0 && picked < kinds.size()) {
            ItemStack beans = kinds.get(picked).toStack();
            event.getToolTip().add(beans.getHoverName());
            event.getToolTip().add(BeanLooks.describeLooks(BeanLooks.of(beans).looks()));
            event.getToolTip().add(BeanLooks.describeGrowth(BeanLooks.of(beans)));
        }
    }

    /** All the kinds in rows, with the picked one marked. */
    private record Image(BagContents contents) implements ClientTooltipComponent {

        private static final int COLUMNS = 8;
        private static final int CELL = 18;
        private static final int GAP = 3;
        private static final int PICKED = 0x80FFFFFF;

        @Override
        public int getHeight() {
            return Math.ceilDiv(contents.kinds().size(), COLUMNS) * CELL + GAP;
        }

        @Override
        public int getWidth(Font font) {
            return Math.min(contents.kinds().size(), COLUMNS) * CELL;
        }

        @Override
        public void renderImage(Font font, int left, int top, GuiGraphics graphics) {
            boolean isPicked = slot != null && BeanBagItem.getContents(slot.getItem()).equals(contents);
            for (int i = 0; i < contents.kinds().size(); i++) {
                int x = left + i % COLUMNS * CELL;
                int y = top + i / COLUMNS * CELL;
                if (isPicked && i == picked) {
                    graphics.fill(x, y, x + CELL, y + CELL, PICKED);
                }
                ItemStack beans = contents.kinds().get(i).toStack();
                graphics.renderItem(beans, x + 1, y + 1);
                graphics.renderItemDecorations(font, beans, x + 1, y + 1);
            }
        }
    }
}
