package com.mcmodders.bakersbounty.menu;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.items.ScoringPatternItem;
import com.mcmodders.bakersbounty.items.SickleItem;
import com.mcmodders.bakersbounty.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * One slot for a scoring pattern, opened by using a sickle on a shaped loaf. Putting a pattern in cuts it right away and
 * closes the screen, so the cut is seen on the loaf itself. The pattern goes back to the player.
 */
public class ScoringMenu extends AbstractContainerMenu {

    public static final int PATTERN_X = 30;
    public static final int PATTERN_Y = 35;
    private static final int INVENTORY_Y = 84;
    private static final int PLAYER_SLOTS = 36;

    private final Player player;
    private final BlockPos pos;
    private final InteractionHand hand;
    private final Container pattern = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };

    public ScoringMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, data.readBlockPos(), data.readEnum(InteractionHand.class));
    }

    public ScoringMenu(int id, Inventory inventory, BlockPos pos, InteractionHand hand) {
        super(ModMenus.SCORING.get(), id);
        this.player = inventory.player;
        this.pos = pos;
        this.hand = hand;
        addSlot(new Slot(pattern, 0, PATTERN_X, PATTERN_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ScoringPatternItem;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58));
        }
    }

    /** The dough being scored, or null once it is gone or cut. */
    @Nullable
    public DoughBlockEntity getDough() {
        return player.level().getBlockEntity(pos) instanceof DoughBlockEntity dough && dough.canScore() ? dough : null;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        ItemStack stack = pattern.getItem(0);
        DoughBlockEntity dough = getDough();
        if (!player.level().isClientSide && dough != null && stillValid(player) && stack.getItem() instanceof ScoringPatternItem item) {
            dough.score(item.getScoring());
            player.getItemInHand(hand).hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
    }

    /** Also false once the loaf is cut, which closes the screen on the next tick. */
    @Override
    public boolean stillValid(Player player) {
        return getDough() != null && player.canInteractWithBlock(pos, 4) && player.mayBuild()
                && player.getItemInHand(hand).getItem() instanceof SickleItem;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        clearContainer(player, pattern);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index == 0 ? !moveItemStackTo(stack, 1, 1 + PLAYER_SLOTS, true) : !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }
}
