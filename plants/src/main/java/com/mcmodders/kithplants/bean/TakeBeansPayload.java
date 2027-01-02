package com.mcmodders.kithplants.bean;

import com.mcmodders.kithplants.KithPlants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A player picked one kind of bean out of a bag in this slot, to have it on the cursor. */
public record TakeBeansPayload(int menu, int slot, Bean bean) implements CustomPacketPayload {

    public static final Type<TakeBeansPayload> TYPE = new Type<>(KithPlants.id("take_beans"));

    private static final StreamCodec<ByteBuf, TakeBeansPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TakeBeansPayload::menu,
            ByteBufCodecs.VAR_INT, TakeBeansPayload::slot,
            Bean.STREAM_CODEC, TakeBeansPayload::bean,
            TakeBeansPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, TakeBeansPayload::handle);
    }

    @Override
    public Type<TakeBeansPayload> type() {
        return TYPE;
    }

    private void handle(IPayloadContext context) {
        AbstractContainerMenu open = context.player().containerMenu;
        if (open.containerId == menu && slot >= 0 && slot < open.slots.size() && open.stillValid(context.player()) && !context.player().isSpectator()) {
            take(context.player(), open, open.getSlot(slot), bean);
        }
    }

    /** On both sides. */
    public static void take(Player player, AbstractContainerMenu menu, Slot slot, Bean bean) {
        ItemStack bag = slot.getItem();
        if (!(bag.getItem() instanceof BeanBagItem) || !menu.getCarried().isEmpty() || !slot.allowModification(player)) {
            return;
        }
        ItemStack beans = BeanBagItem.take(bag, bean, Item.DEFAULT_MAX_STACK_SIZE);
        if (!beans.isEmpty()) {
            menu.setCarried(beans);
            slot.setChanged();
            BeanBagItem.play(player, false);
        }
    }
}
