package com.mcmodders.kithplants.thyme;

import com.mcmodders.foodways.SlowClock;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** The sprigs in a bunch and how long they have hung there. */
public class ThymeBunchBlockEntity extends BlockEntity {

    public record View(int count, Looks looks) {
    }

    public static final ModelProperty<View> VIEW = new ModelProperty<>();

    static final int MOST_SPRIGS = 8;

    private static final int DRYING_TICKS = SlowClock.DAY;

    /** Fresh ones, also when they have dried. */
    private ItemStack sprigs = ThymeSprigItem.of(ThymeLooks.WILD, 1);
    private int hung;
    private final SlowClock clock = new SlowClock();

    public ThymeBunchBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.THYME_BUNCH_ENTITY.get(), pos, state);
    }

    void hang(ItemStack fresh) {
        sprigs = fresh;
        clock.start(level);
        setChanged();
        if (level.isClientSide) {
            requestModelDataUpdate();
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Lets the time pass that has gone by. Whether they are dry by now. */
    boolean dry() {
        hung += clock.advance(level);
        setChanged();
        return hung >= DRYING_TICKS;
    }

    ItemStack getSprigs() {
        return getBlockState().getValue(ThymeBunchBlock.DRY) ? ThymeSprigItem.dry(sprigs) : sprigs.copy();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Sprigs", sprigs.save(registries));
        tag.putInt("Hung", hung);
        clock.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ItemStack.parse(registries, tag.getCompound("Sprigs")).ifPresent(saved -> sprigs = saved);
        hung = tag.getInt("Hung");
        clock.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(VIEW, new View(sprigs.getCount(), ThymeLooks.of(sprigs))).build();
    }
}
