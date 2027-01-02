package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.Foodways;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import io.netty.buffer.ByteBuf;

/** The player picked what their beater marks. */
@EventBusSubscriber(modid = Foodways.MODID)
public record PickMarkPayload(boolean offHand, Mark mark) implements CustomPacketPayload {

    public static final Type<PickMarkPayload> TYPE = new Type<>(Foodways.id("pick_mark"));
    public static final StreamCodec<ByteBuf, PickMarkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PickMarkPayload::offHand,
            Mark.STREAM_CODEC, PickMarkPayload::mark,
            PickMarkPayload::new);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, PickMarkPayload::handle);
    }

    private void handle(IPayloadContext context) {
        ItemStack held = context.player().getItemInHand(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (held.is(Feasts.BEATER)) {
            held.set(Feasts.MARK, mark);
        }
    }

    @Override
    public Type<PickMarkPayload> type() {
        return TYPE;
    }
}
