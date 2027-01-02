package com.mcmodders.foodways.feast;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;

/**
 * Who sits where at the feast. The chairs are no slots, because they can be anywhere on the map: a click on one is sent
 * as a button, whose number is the chair's place in the room.
 */
public class PlannerMenu extends AbstractContainerMenu {

    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 132;
    private static final int SLOT = 18;

    private final Level level;
    private final BlockPos pos;

    public PlannerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }

    public PlannerMenu(int id, Inventory inventory, BlockPos pos) {
        super(Feasts.PLANNER.get(), id);
        level = inventory.player.level();
        this.pos = pos;
        for (int i = 0; i < 36; i++) {
            int row = i / 9 - 1;
            addSlot(new Slot(inventory, i, INVENTORY_X + i % 9 * SLOT, row < 0 ? INVENTORY_Y + 3 * SLOT + 4 : INVENTORY_Y + row * SLOT));
        }
    }

    @Nullable
    public TriangleBlockEntity getTriangle() {
        return DiningRooms.get(level, pos);
    }

    public static int getButton(DiningRoom room, BlockPos seat) {
        BoundingBox box = room.getBox();
        return seat.getX() - box.minX() + box.getXSpan() * (seat.getZ() - box.minZ() + box.getZSpan() * (seat.getY() - box.minY()));
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        TriangleBlockEntity triangle = getTriangle();
        if (triangle == null || button < 0) {
            return false;
        }
        BoundingBox box = triangle.getRoom().orElseThrow().getBox();
        int floor = box.getXSpan() * box.getZSpan();
        BlockPos seat = new BlockPos(box.minX() + button % box.getXSpan(), box.minY() + button / floor, box.minZ() + button % floor / box.getXSpan());
        setCarried(triangle.clickSeat(player, seat, getCarried()));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        TriangleBlockEntity triangle = getTriangle();
        Slot slot = slots.get(index);
        // Only the server knows the seats for sure, and tells the client what is left
        if (!level.isClientSide && triangle != null && triangle.seatAnywhere(slot.getItem())) {
            slot.remove(1);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(level, pos), player, Feasts.TRIANGLE.get());
    }
}
