package com.mcmodders.kithplants.thyme;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.Feedable;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.Spots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** What a thyme bush is and how far each of its four sides has grown, on the ground or in a pot. It never ticks. */
public class ThymeBlockEntity extends BlockEntity implements Spots, Feedable {

    public record View(List<ThymeSide> sides, Looks looks, long seed) {
    }

    public static final ModelProperty<View> VIEW = new ModelProperty<>();

    /** Which way each side points, in quarter turns around the middle. */
    private static final int[][] SIDES = {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}};
    // In pixels, by length
    private static final double[] REACH = {3, 4.5, 6.5, 8};
    private static final double[] HEIGHTS = {2, 5, 8, 11};

    /** A click this soon after the last is taken for the same one being held, which comes every 4 ticks. */
    private static final int HOLDING_TICKS = 6;
    private static final int NO_SIDE = -1;

    private Strain strain = ThymeLooks.WILD;
    private final ThymeSide[] sides = new ThymeSide[SIDES.length];

    private int usedSide = NO_SIDE;
    private long usedAt = Long.MIN_VALUE / 2;

    /** Without anything planted or loaded into it, it is a wild bush that nobody has ever trimmed. */
    public ThymeBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.THYME_ENTITY.get(), pos, state);
        RandomSource random = RandomSource.create(Mth.getSeed(pos));
        for (int side = 0; side < SIDES.length; side++) {
            sides[side] = ThymeSide.wild(random.nextInt(ThymeSide.LONGEST - 1, ThymeSide.LONGEST + 1), random.nextInt(3));
        }
    }

    private ThymeBlock getBlock() {
        return (ThymeBlock) getBlockState().getBlock();
    }

    public Strain getStrain() {
        return strain;
    }

    public ThymeSide get(int side) {
        return sides[side];
    }

    void plant(Strain planted) {
        strain = planted;
        Arrays.fill(sides, ThymeSide.NEW);
        changed();
    }

    // What a player aims at

    @Override
    public int getAimed(Vec3 point) {
        boolean east = point.x - worldPosition.getX() >= 0.5;
        boolean south = point.z - worldPosition.getZ() >= 0.5;
        return IntStream.range(0, SIDES.length).filter(side -> SIDES[side][0] > 0 == east && SIDES[side][1] > 0 == south).findFirst().orElse(0);
    }

    @Override
    public AABB getBox(int side) {
        ThymeBlock block = getBlock();
        int length = Math.min(sides[side].length(), block.getLongest());
        double reach = REACH[length] * block.getScale() / 16;
        double soil = block.getSoilHeight() / 16;
        return new AABB(0.5, soil, 0.5, 0.5 + SIDES[side][0] * reach, soil + HEIGHTS[length] * block.getScale() / 16, 0.5 + SIDES[side][1] * reach);
    }

    // Growing

    /**
     * Each side goes a step on by itself, if the roll says so.
     *
     * @param growChance to get longer
     * @param ageChance  to age, once at its full length
     * @param oddChance  that a side which reaches its full length has an odd branch. There is never more than one on a bush
     */
    void grow(RandomSource random, float growChance, float ageChance, float oddChance) {
        boolean changed = false;
        int longest = getBlock().getLongest();
        for (int side = 0; side < sides.length; side++) {
            ThymeSide old = sides[side];
            if (random.nextFloat() >= (old.length() < longest ? growChance : ageChance)) {
                continue;
            }
            sides[side] = old.length() < longest ? old.grow() : old.age();
            if (old.length() == longest - 1 && !hasOdd() && random.nextFloat() < oddChance) {
                sides[side] = sides[side].withOdd(strain.sport(random, ThymeLooks.KINDS).looks());
            }
            changed |= !sides[side].equals(old);
        }
        if (changed) {
            changed();
        }
    }

    private boolean hasOdd() {
        return Arrays.stream(sides).anyMatch(side -> side.odd().isPresent());
    }

    /** Time makes a grown bush woody, so beans leave it alone. */
    @Override
    public boolean canGrowFaster() {
        return !isGrown();
    }

    /** It grows the same in every climate. */
    @Override
    public boolean isFed() {
        return false;
    }

    boolean isGrown() {
        return Arrays.stream(sides).allMatch(side -> side.length() >= getBlock().getLongest());
    }

    // Trimming

    public boolean canCutBack() {
        return Arrays.stream(sides).anyMatch(ThymeSide::canTrim);
    }

    /**
     * Whether this is still the same press of use that trimmed this side, or cut back the bush. Otherwise holding it would
     * go on until nothing is left.
     */
    boolean isHeld(int side) {
        if (level.getGameTime() - usedAt >= HOLDING_TICKS || usedSide != NO_SIDE && usedSide != side && sides[side].canTrim()) {
            return false;
        }
        usedAt = level.getGameTime();
        return true;
    }

    private void use(int side) {
        usedSide = side;
        usedAt = level.getGameTime();
    }

    /** On the client this only takes note of the click. The server says what became of the bush. */
    List<ItemStack> trim(int side) {
        use(side);
        ThymeSide old = sides[side];
        if (level.isClientSide) {
            return List.of();
        }
        List<ItemStack> sprigs = getSprigs(old, old.trimmings(getBlock().getLongest()));
        sides[side] = old.trim(getBlock().getLongest(), getBlock().getMostBushy());
        changed();
        return sprigs;
    }

    List<ItemStack> cutBack() {
        use(NO_SIDE);
        if (level.isClientSide) {
            return List.of();
        }
        List<ItemStack> sprigs = getAllSprigs();
        for (int side = 0; side < sides.length; side++) {
            sides[side] = sides[side].cutBack();
        }
        changed();
        return sprigs;
    }

    private List<ItemStack> getSprigs(ThymeSide side, int count) {
        List<ItemStack> sprigs = new ArrayList<>();
        if (count > 0) {
            sprigs.add(ThymeSprigItem.of(strain, count));
        }
        side.odd().ifPresent(looks -> sprigs.add(ThymeSprigItem.of(new Strain(strain.suits(), looks), 1)));
        return sprigs;
    }

    private List<ItemStack> getAllSprigs() {
        List<ItemStack> sprigs = new ArrayList<>();
        for (ThymeSide side : sides) {
            sprigs.addAll(getSprigs(side, side.sprigs()));
        }
        return sprigs;
    }

    /** At least one to plant again. */
    List<ItemStack> getDrops() {
        List<ItemStack> sprigs = getAllSprigs();
        if (sprigs.stream().noneMatch(stack -> strain.equals(Strain.of(stack)))) {
            sprigs.add(ThymeSprigItem.of(strain, 1));
        }
        return sprigs;
    }

    // Saving and sending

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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        Strain.CODEC.encodeStart(NbtOps.INSTANCE, strain).ifSuccess(saved -> tag.put("Strain", saved));
        ThymeSide.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.of(sides)).ifSuccess(saved -> tag.put("Sides", saved));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Strain")) {
            Strain.CODEC.parse(NbtOps.INSTANCE, tag.get("Strain")).ifSuccess(saved -> strain = saved);
        }
        if (tag.contains("Sides")) {
            ThymeSide.CODEC.listOf(SIDES.length, SIDES.length).parse(NbtOps.INSTANCE, tag.get("Sides")).ifSuccess(saved -> saved.toArray(sides));
        }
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
        return ModelData.builder().with(VIEW, new View(List.of(sides), strain.looks(), Mth.getSeed(worldPosition))).build();
    }
}
