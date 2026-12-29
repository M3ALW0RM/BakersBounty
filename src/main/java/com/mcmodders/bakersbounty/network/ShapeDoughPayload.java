package com.mcmodders.bakersbounty.network;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when the player picks a shape on the wheel. The server works out everything else itself. */
public record ShapeDoughPayload(InteractionHand hand, DoughShape shape, boolean big) implements CustomPacketPayload {

    public static final Type<ShapeDoughPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "shape_dough"));

    public static final StreamCodec<FriendlyByteBuf, ShapeDoughPayload> STREAM_CODEC = StreamCodec.composite(
            NeoForgeStreamCodecs.enumCodec(InteractionHand.class), ShapeDoughPayload::hand,
            NeoForgeStreamCodecs.enumCodec(DoughShape.class), ShapeDoughPayload::shape,
            ByteBufCodecs.BOOL, ShapeDoughPayload::big,
            ShapeDoughPayload::new);

    @Override
    public Type<ShapeDoughPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        if (!context.player().isSpectator() && context.player().isAlive()) {
            DoughShaping.shape(context.player(), hand, shape, big);
        }
    }
}
