package com.mcmodders.bakersbounty.blockentities;

import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class ThreshingPileBlockEntity extends BlockEntity {

    public static final String GRAIN_WHEAT = "wheat";
    public static final String GRAIN_EINKORN = "einkorn";

    private final List<String> grainStack = new ArrayList<>();

    public ThreshingPileBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THRESHING_PILE.get(), pos, state);
    }

    public void addGrain(String grainType) {
        grainStack.add(grainType);
        setChanged();
    }

    public String removeTopGrain() {
        if (grainStack.isEmpty()) return GRAIN_WHEAT;
        String top = grainStack.remove(grainStack.size() - 1);
        setChanged();
        return top;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (String grain : grainStack) {
            ItemStack sheaf = grain.equals(GRAIN_EINKORN)
                    ? new ItemStack(ModItems.DRIED_EINKORN_SHEAF.get())
                    : new ItemStack(ModItems.DRIED_WHEAT_SHEAF.get());
            Block.popResource(level, pos, sheaf);
        }
        grainStack.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (String grain : grainStack) {
            list.add(StringTag.valueOf(grain));
        }
        tag.put("GrainStack", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grainStack.clear();
        ListTag list = tag.getList("GrainStack", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            grainStack.add(list.getString(i));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
