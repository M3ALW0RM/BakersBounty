package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.Feedable;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.Feeding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import javax.annotation.Nullable;

/** Remembers the strain of one plant, in its lower block. It never ticks, so a big field costs nothing. */
public class ChiliBlockEntity extends BlockEntity implements Feedable {

    /** What the model needs to know. The block state has the rest. */
    public record View(int off, Looks looks, long seed) {
    }

    public static final ModelProperty<View> VIEW = new ModelProperty<>();
    private static final int UNKNOWN = -1;

    private Strain strain = ChiliBlock.WILD;
    /** What the seed was, or null if that isn't known, as for wild plants and those from before it was saved. */
    @Nullable
    private Strain planted;
    private boolean ripened;
    /** How often it was picked. */
    private int picked;
    /** Whether beans help with the chilies it has now. It keeps that until they are picked, so that it never shrinks. */
    private boolean fed;
    /** Only used on the client, which doesn't always know the biomes around the edge of what it has loaded. */
    private int sentOff = UNKNOWN;

    public ChiliBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.CHILI_PLANT_ENTITY.get(), pos, state);
    }

    public Strain getStrain() {
        return strain;
    }

    /**
     * What the seed is that it leaves when it is dug up. Before it has been ripe that is the one that was planted, or players could
     * dig plants up to read what they became and try again, without waiting for a single chili.
     */
    public Strain getSeedStrain() {
        return ripened || planted == null ? strain : planted;
    }

    void ripen() {
        ripened = true;
        setChanged();
    }

    /** How many steps the climate here is off from what the plant likes, or one less next to beans. */
    public int getStepsOff() {
        return level.isClientSide && sentOff != UNKNOWN ? sentOff : Math.max(0, strain.suits().distance(getClimate()) - (fed ? 1 : 0));
    }

    /** While it has no chilies yet. */
    void lookForBeans() {
        if (!fed && Feeding.isFed(level, worldPosition)) {
            fed = true;
            changed();
        }
    }

    @Override
    public boolean isFed() {
        return fed;
    }

    @Override
    public boolean canGrowFaster() {
        return strain.suits().equals(getClimate());
    }

    public int getPicked() {
        return picked;
    }

    /** How often it can be picked in all, before it withers. */
    public int getHarvests() {
        return ChiliShape.harvests(getStepsOff());
    }

    /** Whether it has more harvests in it. */
    boolean pick() {
        picked++;
        fed = Feeding.isFed(level, worldPosition);
        changed();
        return picked < getHarvests();
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private Climate getClimate() {
        return Climate.of(level.getBiome(worldPosition).value());
    }

    public ChiliShape getShape() {
        BlockState state = getBlockState();
        return ChiliShape.of(state.getValue(ChiliBlock.AGE), state.getValue(ChiliBlock.PART) == ChiliPart.LOWER,
                getStepsOff(), getSeed());
    }

    private long getSeed() {
        return Mth.getSeed(worldPosition);
    }

    /** Settles what this plant turns out to be. */
    void vary(RandomSource random) {
        strain = strain.vary(random, getClimate(), ChiliLooks.KINDS);
        picked = 0;
        setChanged();
    }

    /** Seeds that were renamed give a variety with that name. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        strain = input.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD);
        Component name = input.get(DataComponents.CUSTOM_NAME);
        if (name != null) {
            strain = strain.named(name.getString());
        }
        planted = strain;
        ripened = false;
        fed = false;
        if (level != null && level.isClientSide) {
            refreshModel();
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(Foodways.STRAIN, strain);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        Strain.CODEC.encodeStart(NbtOps.INSTANCE, strain).ifSuccess(saved -> tag.put("Strain", saved));
        if (planted != null) {
            Strain.CODEC.encodeStart(NbtOps.INSTANCE, planted).ifSuccess(saved -> tag.put("Planted", saved));
        }
        tag.putBoolean("Ripened", ripened);
        tag.putInt("Picked", picked);
        tag.putBoolean("Fed", fed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        strain = Strain.CODEC.parse(NbtOps.INSTANCE, tag.get("Strain")).result().orElse(ChiliBlock.WILD);
        planted = Strain.CODEC.parse(NbtOps.INSTANCE, tag.get("Planted")).result().orElse(null);
        ripened = tag.getBoolean("Ripened");
        picked = tag.getInt("Picked");
        fed = tag.getBoolean("Fed");
        sentOff = tag.contains("StepsOff") ? tag.getInt("StepsOff") : UNKNOWN;
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Strain");
        tag.remove("Planted");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("StepsOff", getStepsOff());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        refreshModel();
    }

    private void refreshModel() {
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        // The upper block is drawn from what this one knows, and can be in another section of the chunk
        BlockPos above = worldPosition.above();
        level.sendBlockUpdated(above, level.getBlockState(above), level.getBlockState(above), Block.UPDATE_ALL);
    }

    @Override
    public ModelData getModelData() {
        return level == null ? ModelData.EMPTY
                : ModelData.builder().with(VIEW, new View(getStepsOff(), strain.looks(), getSeed())).build();
    }
}
