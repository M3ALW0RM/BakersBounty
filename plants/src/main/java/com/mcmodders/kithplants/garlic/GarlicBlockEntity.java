package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.Feedable;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.Spots;
import com.mcmodders.kithplants.bean.Feeding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Up to three garlic plants in one block, each with its own strain and age. It never ticks, so a big field costs nothing. */
public class GarlicBlockEntity extends BlockEntity implements Spots, Feedable {

    /** What the model needs to know about one plant. */
    public record Shown(int spot, int age, int off, int cloves, int tugs, boolean cut, Looks looks) {
    }

    public record View(List<Shown> plants, long seed) {
        /** Null if nothing grows there. */
        @Nullable
        public Shown at(int spot) {
            return plants.stream().filter(shown -> shown.spot == spot).findFirst().orElse(null);
        }
    }

    public static final ModelProperty<View> VIEW = new ModelProperty<>();

    /** Where a plant can stand, in pixels from the corner of the block. */
    private static final double[][] CENTERS = {{4.5, 4.5}, {11.5, 4.5}, {8, 11.5}};
    public static final int SPOTS = CENTERS.length;
    private static final double HALF_WIDTH = 2.5;
    /** In pixels, by age. */
    private static final int[] HEIGHTS = {3, 5, 7, 9, 13, 13, 15, 15, 15, 15};

    /** Without its scape. */
    private static final int MOST_HEIGHT_OF_LEAVES = 10;

    /** Null where nothing grows. */
    private final GarlicPlant[] plants = new GarlicPlant[SPOTS];
    /** Only used on the client, which doesn't always know the biomes around the edge of what it has loaded. */
    @Nullable
    private Climate sentClimate;

    /** Without anything planted or loaded into it, it is a wild clump. */
    public GarlicBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.GARLIC_PLANT_ENTITY.get(), pos, state);
        RandomSource random = RandomSource.create(Mth.getSeed(pos));
        int count = 1 + random.nextInt(SPOTS);
        for (int spot = 0; spot < count; spot++) {
            plants[spot] = GarlicPlant.wild(random.nextInt(GarlicPlant.RIPE, GarlicPlant.IN_SEED + 1), count);
        }
    }

    // The spots

    @Nullable
    public GarlicPlant get(int spot) {
        return plants[spot];
    }

    public int count() {
        return (int) Arrays.stream(plants).filter(Objects::nonNull).count();
    }

    public boolean hasRoom() {
        return count() < SPOTS;
    }

    public static double centerX(int spot) {
        return CENTERS[spot][0] / 16;
    }

    public static double centerZ(int spot) {
        return CENTERS[spot][1] / 16;
    }

    @Override
    public AABB getBox(int spot) {
        double half = HALF_WIDTH / 16;
        int height = plants[spot].isCut() ? MOST_HEIGHT_OF_LEAVES : HEIGHTS[plants[spot].age()];
        return new AABB(centerX(spot) - half, 0, centerZ(spot) - half,
                centerX(spot) + half, height / 16.0, centerZ(spot) + half);
    }

    @Override
    public int getAimed(Vec3 point) {
        return findNearest(point, true);
    }

    private int findNearest(Vec3 point, boolean planted) {
        int nearest = -1;
        double least = Double.MAX_VALUE;
        for (int spot = 0; spot < SPOTS; spot++) {
            double distance = Mth.square(point.x - worldPosition.getX() - centerX(spot)) + Mth.square(point.z - worldPosition.getZ() - centerZ(spot));
            if (plants[spot] != null == planted && distance < least) {
                nearest = spot;
                least = distance;
            }
        }
        return nearest;
    }

    // Changes

    void clear() {
        Arrays.fill(plants, null);
    }

    /** In the free spot nearest to this point. */
    void plant(Strain strain, boolean sown, Vec3 point) {
        plants[findNearest(point, false)] = GarlicPlant.plant(strain, sown);
        int count = count();
        for (int spot = 0; spot < SPOTS; spot++) {
            if (plants[spot] != null) {
                plants[spot] = plants[spot].crowded(count);
            }
        }
        changed();
    }

    /** One step. A plant that sprouts again shares the block with whatever is there by then. */
    void grow(int spot, RandomSource random) {
        set(spot, plants[spot].grow(random, getClimate(), Feeding.isFed(level, worldPosition)).crowded(count()));
    }

    void set(int spot, @Nullable GarlicPlant plant) {
        plants[spot] = plant;
        changed();
    }

    private void changed() {
        setChanged();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            requestModelDataUpdate();
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // Beans

    @Override
    public boolean isFed() {
        return Arrays.stream(plants).anyMatch(plant -> plant != null && plant.fed() && !plant.isRipe());
    }

    /** Not once any of them is ripe, because time would only make that one wither. */
    @Override
    public boolean canGrowFaster() {
        return Arrays.stream(plants).filter(Objects::nonNull).allMatch(plant -> plant.strain().suits().equals(getClimate()) && !plant.isRipe());
    }

    // What grows here

    public Climate getClimate() {
        return level.isClientSide && sentClimate != null ? sentClimate : Climate.of(level.getBiome(worldPosition).value());
    }

    public int getCloves(int spot) {
        return plants[spot].cloves(getClimate());
    }

    List<ItemStack> getDrops() {
        List<ItemStack> drops = new ArrayList<>();
        for (GarlicPlant plant : plants) {
            if (plant != null) {
                drops.addAll(plant.getDrops(getClimate()));
            }
        }
        return drops;
    }

    // Saving and sending

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag saved = new ListTag();
        for (int i = 0; i < SPOTS; i++) {
            if (plants[i] != null) {
                int spot = i;
                GarlicPlant.CODEC.encodeStart(NbtOps.INSTANCE, plants[i]).ifSuccess(plant -> {
                    ((CompoundTag) plant).putInt("spot", spot);
                    saved.add(plant);
                });
            }
        }
        tag.put("Plants", saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Plants")) {
            clear();
            for (Tag saved : tag.getList("Plants", Tag.TAG_COMPOUND)) {
                int spot = Mth.clamp(((CompoundTag) saved).getInt("spot"), 0, SPOTS - 1);
                GarlicPlant.CODEC.parse(NbtOps.INSTANCE, saved).ifSuccess(plant -> plants[spot] = plant);
            }
        }
        sentClimate = tag.contains("Climate") ? Climate.CODEC.parse(NbtOps.INSTANCE, tag.get("Climate")).result().orElse(null) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        Climate.CODEC.encodeStart(NbtOps.INSTANCE, getClimate()).ifSuccess(climate -> tag.put("Climate", climate));
        return tag;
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
        if (level == null) {
            return ModelData.EMPTY;
        }
        List<Shown> shown = new ArrayList<>();
        for (int spot = 0; spot < SPOTS; spot++) {
            GarlicPlant plant = plants[spot];
            if (plant != null) {
                shown.add(new Shown(spot, plant.age(), plant.stepsOff(getClimate()), getCloves(spot), plant.tugs(), plant.isCut(), plant.strain().looks()));
            }
        }
        return ModelData.builder().with(VIEW, new View(List.copyOf(shown), Mth.getSeed(worldPosition))).build();
    }
}
