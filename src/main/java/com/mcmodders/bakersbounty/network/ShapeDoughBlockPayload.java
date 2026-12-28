package com.mcmodders.bakersbounty.network;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.DoughShape;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent when the player picks a shape on the wheel for dough lying on a block. */
public record ShapeDoughBlockPayload(BlockPos pos, DoughShape shape, boolean big) implements CustomPacketPayload {

    public static final Type<ShapeDoughBlockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "shape_dough_block"));

    public static final StreamCodec<FriendlyByteBuf, ShapeDoughBlockPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ShapeDoughBlockPayload::pos,
            NeoForgeStreamCodecs.enumCodec(DoughShape.class), ShapeDoughBlockPayload::shape,
            ByteBufCodecs.BOOL, ShapeDoughBlockPayload::big,
            ShapeDoughBlockPayload::new);

    @Override
    public Type<ShapeDoughBlockPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        Player player = context.player();
        if (player.isAlive() && player.mayBuild() && player.canInteractWithBlock(pos, 1.0)
                && player.level().mayInteract(player, pos)
                && player.level().getBlockEntity(pos) instanceof DoughBlockEntity dough) {
            dough.shapeInto(player, shape, big);
        }
    }
}
