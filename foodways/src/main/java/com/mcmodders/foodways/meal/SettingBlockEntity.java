package com.mcmodders.foodways.meal;

import com.mcmodders.foodways.Foodways;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

import java.util.Arrays;
import java.util.List;

/** The foods set out on one block, in four spots: bit 1 of a spot's number is east, bit 2 is south. */
public class SettingBlockEntity extends BlockEntity {

    public static final int SPOTS = 4;
    /** How many bites a food takes, each by whoever wants it, unless it is cut into slices. */
    private static final int BITES = 3;
    private static final double NEAR = 4.5 / 16;
    private static final double FAR = 11.5 / 16;
    /** Slower than holding use repeats, so eating keeps a steady pace. */
    private static final int BITE_COOLDOWN = 5;
    private static final int LONG_AGO = 1000;

    private final NonNullList<ItemStack> foods = NonNullList.withSize(SPOTS, ItemStack.EMPTY);
    private final int[] bites = new int[SPOTS];
    /** Whether a meal is going on here. Not saved, since meals end when the server stops. */
    private boolean inMeal;

    // In this side's game time, for the cooldown and the animation
    private final long[] placedAt = new long[SPOTS];
    private final long[] bittenAt = new long[SPOTS];

    public SettingBlockEntity(BlockPos pos, BlockState state) {
        super(Foodways.SETTING_ENTITY.get(), pos, state);
        Arrays.fill(placedAt, -LONG_AGO);
        Arrays.fill(bittenAt, -LONG_AGO);
    }

    public ItemStack getFood(int spot) {
        return foods.get(spot);
    }

    /** How many bites or slices there are to the food here. */
    public int getMaxBites(int spot) {
        return foods.get(spot).getOrDefault(Foodways.SLICES, BITES);
    }

    /** How many of them have been eaten. */
    public int getBites(int spot) {
        return bites[spot];
    }

    public List<ItemStack> getFoods() {
        return foods.stream().filter(food -> !food.isEmpty()).toList();
    }

    public boolean isEmpty() {
        return getFoods().isEmpty();
    }

    public boolean isFull() {
        return getFoods().size() == SPOTS;
    }

    public boolean isInMeal() {
        return inMeal;
    }

    public void setInMeal(boolean inMeal) {
        if (this.inMeal != inMeal) {
            this.inMeal = inMeal;
            sync();
        }
    }

    /** Food that somebody started can always be finished, but not picked up. */
    public boolean canBite(int spot) {
        return spot >= 0 && !foods.get(spot).isEmpty() && (inMeal || bites[spot] > 0);
    }

    /** Whether the player is hungry enough for this food, by Minecraft's own rule. Some foods always go down, such as golden apples. */
    public boolean canFeed(Player player, int spot) {
        FoodProperties properties = foods.get(spot).getFoodProperties(player);
        return player.canEat(properties != null && properties.canAlwaysEat());
    }

    public Vec3 getCenter(int spot) {
        return Vec3.atLowerCornerOf(worldPosition).add(getX(spot), 0, getZ(spot));
    }

    /** Where the spot is within the block. */
    public static double getX(int spot) {
        return (spot & 1) == 0 ? NEAR : FAR;
    }

    public static double getZ(int spot) {
        return (spot & 2) == 0 ? NEAR : FAR;
    }

    public float getTicksSincePlaced(int spot, float partialTick) {
        return level.getGameTime() - placedAt[spot] + partialTick;
    }

    public float getTicksSinceBite(int spot, float partialTick) {
        return level.getGameTime() - bittenAt[spot] + partialTick;
    }

    public VoxelShape getOutline() {
        VoxelShape shape = Shapes.empty();
        for (int spot = 0; spot < SPOTS; spot++) {
            if (!foods.get(spot).isEmpty()) {
                double x = getX(spot) * 16;
                double z = getZ(spot) * 16;
                shape = Shapes.or(shape, Block.box(x - 3, 0, z - 3, x + 3, foods.get(spot).has(Foodways.SLICES) ? 4 : 2, z + 3));
            }
        }
        return shape;
    }

    /** The spot closest to there that has food, or -1. */
    public int getFoodNear(Vec3 location) {
        return find(location, false);
    }

    private int find(Vec3 location, boolean free) {
        int nearest = -1;
        for (int spot = 0; spot < SPOTS; spot++) {
            if (foods.get(spot).isEmpty() == free && (nearest < 0
                    || getCenter(spot).distanceToSqr(location) < getCenter(nearest).distanceToSqr(location))) {
                nearest = spot;
            }
        }
        return nearest;
    }

    /** Sets one of these foods down on the free spot closest to there. There has to be one. */
    public void place(Player player, ItemStack stack, Vec3 location) {
        int spot = find(location, true);
        foods.set(spot, stack.copyWithCount(1));
        bites[spot] = 0;
        placedAt[spot] = level.getGameTime();
        stack.consume(1, player);
        play(SoundEvents.WOOD_PLACE, 0.5F, 1.4F);
        sync();
    }

    public void pickUp(Player player, int spot) {
        player.getInventory().placeItemBackInInventory(foods.get(spot));
        foods.set(spot, ItemStack.EMPTY);
        play(SoundEvents.ITEM_PICKUP, 0.3F, 1.2F);
        changed();
    }

    /**
     * One bite feeds its share of the food to this player. The last one leaves the bowl, stick or bottle.
     *
     * @return whether the player took it. A full one can only taste each different food once, during a meal.
     */
    public boolean bite(Player player, int spot) {
        long now = level.getGameTime();
        if (now - bittenAt[spot] < BITE_COOLDOWN) {
            return false;
        }
        ItemStack food = foods.get(spot);
        if (!canFeed(player, spot) && !Meals.canTaste(level, worldPosition, player, food)) {
            return false;
        }
        boolean hungry = player.canEat(false);
        FoodProperties properties = food.getFoodProperties(player);
        int maxBites = getMaxBites(spot);
        int before = bites[spot]++;
        bittenAt[spot] = now;
        if (properties != null) {
            int nutrition = properties.nutrition() * bites[spot] / maxBites - properties.nutrition() * before / maxBites;
            player.getFoodData().eat(new FoodProperties(nutrition, properties.saturation() / maxBites, true,
                    properties.eatSeconds(), properties.usingConvertsTo(), List.of()));
        }
        showBite(spot, food);

        if (bites[spot] >= maxBites) {
            foods.set(spot, ItemStack.EMPTY);
            bites[spot] = 0;
            finish(player, food.copy(), properties);
        }
        Meals.onBite(level, worldPosition, player, food, hungry);
        // Finishing it can have removed the block, for instance by teleporting or a mod's effect
        if (!isRemoved()) {
            changed();
        }
        return true;
    }

    /**
     * One bite by a guest at a feast. The last one leaves the bowl, stick or bottle on the table.
     *
     * @return what it was of, or nothing if somebody else is just taking one
     */
    public ItemStack biteByGuest(LivingEntity guest, int spot) {
        long now = level.getGameTime();
        ItemStack food = foods.get(spot).copy();
        if (now - bittenAt[spot] < BITE_COOLDOWN || food.isEmpty()) {
            return ItemStack.EMPTY;
        }
        bites[spot]++;
        bittenAt[spot] = now;
        showBite(spot, food);
        if (bites[spot] >= getMaxBites(spot)) {
            foods.set(spot, ItemStack.EMPTY);
            bites[spot] = 0;
            FoodProperties properties = food.getFoodProperties(guest);
            ItemStack left = properties == null ? ItemStack.EMPTY : properties.usingConvertsTo().orElse(ItemStack.EMPTY).copy();
            Vec3 center = getCenter(spot);
            Containers.dropItemStack(level, center.x, center.y, center.z, !left.isEmpty() ? left
                    : food.is(Tags.Items.FOODS_SOUP) ? new ItemStack(Items.BOWL) : food.getCraftingRemainingItem());
        }
        Meals.onGuestBite(level, worldPosition, guest, food);
        changed();
        return food;
    }

    private void showBite(int spot, ItemStack food) {
        if (level instanceof ServerLevel server) {
            Vec3 center = getCenter(spot);
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), center.x, center.y + 0.15, center.z, 6, 0.08, 0.05, 0.08, 0.04);
        }
        play(food.getEatingSound(), 0.6F, 0.9F + level.random.nextFloat() * 0.3F);
    }

    /** Lets the item do whatever else eating it does. The bites already fed the player. */
    private void finish(Player player, ItemStack food, FoodProperties properties) {
        if (properties != null) {
            food.set(DataComponents.FOOD, new FoodProperties(0, 0, true, properties.eatSeconds(),
                    properties.usingConvertsTo(), properties.effects()));
        }
        ItemStack left = food.finishUsingItem(level, player);
        if (!left.isEmpty() && !player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(left);
        }
    }

    /** Drops what nobody started. */
    public void dropFood() {
        for (int spot = 0; spot < SPOTS; spot++) {
            if (bites[spot] == 0) {
                Vec3 center = getCenter(spot);
                Containers.dropItemStack(level, center.x, center.y, center.z, foods.get(spot));
            }
            foods.set(spot, ItemStack.EMPTY);
        }
    }

    private void changed() {
        if (isEmpty()) {
            level.removeBlock(worldPosition, false);
        } else {
            sync();
        }
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, foods, registries);
        tag.putIntArray("Bites", bites);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        List<ItemStack> foodsBefore = List.copyOf(foods);
        int[] bitesBefore = bites.clone();
        foods.clear();
        ContainerHelper.loadAllItems(tag, foods, registries);
        Arrays.fill(bites, 0);
        int[] saved = tag.getIntArray("Bites");
        System.arraycopy(saved, 0, bites, 0, Math.min(saved.length, SPOTS));
        inMeal = tag.getBoolean("InMeal");

        // What changed is what the renderer animates
        if (level != null && level.isClientSide) {
            for (int spot = 0; spot < SPOTS; spot++) {
                if (foodsBefore.get(spot).isEmpty() && !foods.get(spot).isEmpty()) {
                    placedAt[spot] = level.getGameTime();
                } else if (bites[spot] > bitesBefore[spot]) {
                    bittenAt[spot] = level.getGameTime();
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putBoolean("InMeal", inMeal);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
