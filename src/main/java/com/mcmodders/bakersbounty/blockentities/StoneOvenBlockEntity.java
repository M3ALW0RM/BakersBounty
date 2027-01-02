package com.mcmodders.bakersbounty.blockentities;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blocks.StoneOvenBlock;
import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.recipes.OvenBakingRecipe;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mcmodders.foodways.Roastable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The fire and the bread in a stone oven. The fire heats the oven while it has fuel, and the oven stays warm for a
 * while after. Bread lies on one of four spots: bit 1 of a spot's number is right, bit 2 is by the fire.
 */
public class StoneOvenBlockEntity extends BlockEntity {

    public static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "oven_fuel"));

    public static final int SPOTS = 4;
    public static final int MAX_FUEL = 4;
    /** A loaf's worth of buns shares one spot. */
    public static final int BUNS_PER_SPOT = 4;

    private static final double SPOT_X = 3 / 16.0;
    private static final double MOUTH_Z = -0.28;
    private static final double FIRE_Z = 0.07;
    private static final double FIRE_FROM_Z = 0.25;

    private static final float SPEED_BY_FIRE = 1;
    private static final float SPEED_BY_MOUTH = 0.6F;

    /** Fuel lasts this many times as long as in a furnace: 75 seconds for a log, 400 for charcoal. */
    private static final int BURN_TIME = 5;
    private static final float HEATING = 1 / 200F;
    private static final float COOLING = 1 / 1200F;
    /** For something that isn't bread, as long as for a loaf. */
    private static final int ROASTING_TIME = 500;
    /** Below this nothing bakes, but nothing is lost either. Fuel still catches fire by itself. */
    private static final float MIN_HEAT = 0.3F;
    /** How many blocks away dough still rises faster. */
    private static final int WARM_DISTANCE = 2;

    /** A hand that just took something out doesn't put it back while use is still held, which repeats faster than this. */
    private static final int PUT_BACK_DELAY = 6;
    /** How long the oven remembers exactly how far something it gave out was baked. */
    private static final int MEMORY = 60 * 20;
    private static final int MAX_REMEMBERED = 8;
    private static final int LONG_AGO = 1000;

    /** One piece of fuel and how many ticks of fire are left in it. */
    public static final class Fuel {
        private final ItemStack item;
        private int left;

        private Fuel(ItemStack item, int left) {
            this.item = item;
            this.left = left;
        }

        public ItemStack getItem() {
            return item;
        }
    }

    /**
     * Something on the oven floor, or up to four buns, both as the dough it was and the golden bread it can become. It can
     * also be something to roast, or a pile of it, which isn't done until bread would be golden, and then stays the same.
     */
    public static final class Loaf {
        private final ItemStack dough;
        private final ItemStack bread;
        private final int time;
        /** See Bake. */
        private float baked;

        private Loaf(ItemStack dough, ItemStack bread, int time, float baked) {
            this.dough = dough;
            this.bread = bread;
            this.time = time;
            this.baked = baked;
        }

        public float getBaked() {
            return baked;
        }

        public ItemStack getDough() {
            return dough;
        }

        /** Whether it isn't bread. */
        public boolean isRoast() {
            return !(dough.getItem() instanceof DoughItem);
        }

        private boolean isPile() {
            return dough.getItem() instanceof Roastable roastable && roastable.getPileSize() > 1;
        }

        /** Not for a roast. */
        public DoughItem getDoughItem() {
            return (DoughItem) dough.getItem();
        }

        private boolean isBig() {
            return !isRoast() && getDoughItem().isBig();
        }

        private boolean isRaw() {
            return isRoast() ? baked < Bake.GOLDEN.getFrom() : Bake.isDough(baked);
        }

        /** What it would be if it was taken out now. */
        public ItemStack getItem() {
            return isRaw() ? dough.copy() : isRoast() ? bread.copy() : Bake.at(baked).applyTo(bread.copy());
        }
    }

    private record Remembered(ItemStack item, float baked, long time) {
    }

    /** A big flatbread is on the first spot, and leaves no room for anything else. */
    private final Loaf[] loaves = new Loaf[SPOTS];
    /** The first one is burning, if any is. */
    private final List<Fuel> fuel = new ArrayList<>();
    private boolean lit;
    private float heat;

    // Not saved, since it is only about the last moments
    private final Deque<Remembered> remembered = new ArrayDeque<>();
    private long lastTaken = -LONG_AGO;
    private final long[] placedAt = new long[SPOTS];
    @Nullable
    private VoxelShape outline;

    public StoneOvenBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STONE_OVEN.get(), pos, state);
        Arrays.fill(placedAt, -LONG_AGO);
    }

    // --- What it looks like now ------------------------------------------------------------------------------------

    public boolean isLit() {
        return lit;
    }

    /** From 0 to 1. */
    public float getHeat() {
        return heat;
    }

    public boolean isHotEnough() {
        return heat >= MIN_HEAT;
    }

    /** Whether there is an oven close enough to warm this place. */
    public static boolean isWarmNear(Level level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-WARM_DISTANCE, -1, -WARM_DISTANCE), pos.offset(WARM_DISTANCE, 1, WARM_DISTANCE))) {
            if (level.getBlockState(near).getBlock() instanceof StoneOvenBlock
                    && level.getBlockEntity(near) instanceof StoneOvenBlockEntity oven && oven.isHotEnough()) {
                return true;
            }
        }
        return false;
    }

    public List<Fuel> getFuel() {
        return fuel;
    }

    /** How big the flames are, from 0 to 1. They die down as the last of the fuel burns up. */
    public float getFlames() {
        return lit ? Mth.clamp(fuel.stream().mapToInt(piece -> piece.left).sum() / 400F, 0.25F, 1) : 0;
    }

    @Nullable
    public Loaf getLoaf(int spot) {
        return loaves[spot];
    }

    public float getTicksSincePlaced(int spot, float partialTick) {
        return level.getGameTime() - placedAt[spot] + partialTick;
    }

    private boolean isWholeFloor(int spot) {
        return spot == 0 && loaves[0] != null && loaves[0].isBig();
    }

    /** The middle of the spot, measured from the middle of the oven. */
    public double getSpotX(int spot) {
        return isWholeFloor(spot) ? 0 : (spot & 1) == 0 ? -SPOT_X : SPOT_X;
    }

    public double getSpotZ(int spot) {
        return isWholeFloor(spot) ? (MOUTH_Z + FIRE_Z) / 2 : isByFire(spot) ? FIRE_Z : MOUTH_Z;
    }

    public static boolean isByFire(int spot) {
        return (spot & 2) != 0;
    }

    public boolean isSteaming(int spot) {
        return loaves[spot] != null && isHotEnough() && loaves[spot].baked > 0.2F && loaves[spot].baked < Bake.DONE;
    }

    /** Adds the bread to the shape of the oven. */
    public VoxelShape getOutline(VoxelShape oven) {
        if (outline == null) {
            outline = oven;
            for (int spot = 0; spot < SPOTS; spot++) {
                if (loaves[spot] != null) {
                    double x = getSpotX(spot);
                    double z = getSpotZ(spot);
                    double radius = isWholeFloor(spot) ? 0.35 : 0.17;
                    double height = loaves[spot].isPile() ? 0.15 : loaves[spot].isRoast() ? 0.24 : getHeight(loaves[spot].getDoughItem().getShape());
                    outline = Shapes.or(outline, StoneOvenBlock.box(getFacing(), x - radius, StoneOvenBlock.FLOOR, z - radius,
                            x + radius, StoneOvenBlock.FLOOR + height, z + radius));
                }
            }
        }
        return outline;
    }

    private static double getHeight(DoughShape shape) {
        return shape == DoughShape.BUN ? 0.13 : shape.isLoaf() ? 0.2 : 0.07;
    }

    private Direction getFacing() {
        return getBlockState().getValue(StoneOvenBlock.FACING);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        outline = null;
    }

    // --- Baking ----------------------------------------------------------------------------------------------------

    /** The same on both sides. The server corrects the client whenever something happens. */
    public void tick() {
        boolean changed = false;
        if (lit) {
            heat = Math.min(heat + HEATING, 1);
            Fuel burning = fuel.getFirst();
            if (--burning.left <= 0) {
                fuel.removeFirst();
                lit = !fuel.isEmpty();
                changed = true;
                if (!lit) {
                    play(SoundEvents.FIRE_EXTINGUISH, 0.2F, 0.8F);
                }
            }
        } else if (heat > 0) {
            heat = Math.max(heat - COOLING, 0);
        } else {
            return;
        }

        if (isHotEnough()) {
            for (int spot = 0; spot < SPOTS; spot++) {
                changed |= loaves[spot] != null && bake(spot, loaves[spot]);
            }
        }

        if (!level.isClientSide) {
            int glow = lit ? Math.max(1, Mth.ceil(heat * StoneOvenBlock.MAX_GLOW)) : isHotEnough() ? 1 : 0;
            if (getBlockState().getValue(StoneOvenBlock.GLOW) != glow) {
                level.setBlockAndUpdate(worldPosition, getBlockState().setValue(StoneOvenBlock.GLOW, glow));
            }
            if (changed) {
                sync();
            } else if (level.getGameTime() % 20 == 0) {
                setChanged();
            }
        }
    }

    /** Returns whether it became something else. That can be heard, so nobody has to stand and watch. */
    private boolean bake(int spot, Loaf loaf) {
        float next = Math.min(loaf.baked + heat * getSpeed(spot) / loaf.time, Bake.DONE);
        boolean wasRaw = loaf.isRaw();
        Bake before = Bake.at(loaf.baked);
        loaf.baked = next;
        boolean changes = wasRaw != loaf.isRaw() || !loaf.isRoast() && before != Bake.at(next);
        if (changes && level instanceof ServerLevel server) {
            play(SoundEvents.CAMPFIRE_CRACKLE, 1.4F, 1.6F);
            Vec3 at = getPosition(getSpotX(spot), 0.45, getSpotZ(spot));
            server.sendParticles(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, 6, 0.06, 0.04, 0.06, 0.01);
        }
        return changes;
    }

    private float getSpeed(int spot) {
        return isWholeFloor(spot) ? (SPEED_BY_FIRE + SPEED_BY_MOUTH) / 2 : isByFire(spot) ? SPEED_BY_FIRE : SPEED_BY_MOUTH;
    }

    private Vec3 getPosition(double x, double y, double z) {
        return StoneOvenBlock.toBlock(getFacing(), x, y, z).add(Vec3.atLowerCornerOf(worldPosition));
    }

    // --- Using it --------------------------------------------------------------------------------------------------

    /** What goes on one spot of the oven floor, or null: shaped dough or our own bread, but not on a stick, or something to roast. */
    @Nullable
    private Loaf createLoaf(ItemStack stack) {
        ItemStack roasted = Roastable.roast(stack);
        if (!roasted.isEmpty() && stack.getItem() instanceof Roastable roastable) {
            int pile = Math.min(stack.getCount(), roastable.getPileSize());
            return new Loaf(stack.copyWithCount(pile), roasted.copyWithCount(pile), ROASTING_TIME, 0);
        }
        ItemStack dough = stack.copyWithCount(1);
        int count = 1;
        boolean isBread = stack.getItem() instanceof BreadItem;
        if (stack.getItem() instanceof BreadItem item) {
            dough = DoughTraits.of(stack).applyTo(new ItemStack(DoughItem.get(item.getGrind(), item.getShape(), item.isBig())));
        }
        SingleRecipeInput input = new SingleRecipeInput(dough);
        if (dough.getItem() instanceof DoughItem item && item.getShape() == DoughShape.BUN) {
            count = Math.min(stack.getCount(), BUNS_PER_SPOT);
        }
        RecipeHolder<OvenBakingRecipe> recipe = dough.getItem() instanceof DoughItem
                ? level.getRecipeManager().getRecipeFor(ModRecipes.OVEN_BAKING_TYPE.get(), input, level).orElse(null) : null;
        if (recipe == null) {
            return null;
        }
        ItemStack bread = isBread ? Bake.GOLDEN.applyTo(stack.copy())
                : recipe.value().assemble(input, level.registryAccess());
        return new Loaf(dough.copyWithCount(count), bread.copyWithCount(count), Math.max(1, recipe.value().getCookingTime()), isBread ? Bake.of(stack).getFrom() : 0);
    }

    /** The free spot this would go on, or -1 if it doesn't fit or doesn't belong here. The client asks too. */
    public int getSpotFor(ItemStack stack, Vec3 location) {
        boolean big = stack.getItem() instanceof DoughItem dough && dough.isBig()
                || stack.getItem() instanceof BreadItem bread && bread.isBig();
        if (createLoaf(stack) == null || isWholeFloor(0) || big && Arrays.stream(loaves).anyMatch(loaf -> loaf != null)) {
            return -1;
        }
        return big ? 0 : findSpot(location, true, false);
    }

    /** What is lying where the player aims, or -1. */
    public int getLoafAt(Vec3 location) {
        return isWholeFloor(0) ? 0 : findSpot(location, false, false);
    }

    /** The spot closest to there, of those that are free or taken. Returns -1 if there is none. */
    private int findSpot(Vec3 location, boolean free, boolean any) {
        Vec3 inside = StoneOvenBlock.toInside(worldPosition, getFacing(), location);
        int nearest = -1;
        double best = Double.MAX_VALUE;
        for (int spot = 0; spot < SPOTS; spot++) {
            double distance = Mth.square(getSpotX(spot) - inside.x) + Mth.square(getSpotZ(spot) - inside.z);
            if ((any || loaves[spot] == null == free) && distance < best) {
                nearest = spot;
                best = distance;
            }
        }
        return nearest;
    }

    /** Whether the player aims at bread, and not at a free spot. */
    private boolean isAimingAtLoaf(Vec3 location) {
        return isWholeFloor(0) || loaves[findSpot(location, false, true)] != null;
    }

    public ItemInteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Vec3 location) {
        boolean client = level.isClientSide;
        if (stack.is(FUEL)) {
            if (!client) {
                addFuel(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(client);
        }
        if (isLighter(stack)) {
            if (!client && !lit) {
                if (fuel.isEmpty()) {
                    hint(player, "no_fuel");
                } else {
                    light();
                    if (stack.is(Items.FIRE_CHARGE)) {
                        stack.consume(1, player);
                    } else {
                        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    }
                }
            }
            return ItemInteractionResult.sidedSuccess(client);
        }

        // With bread in hand, a click on bread takes it too, so an oven is emptied in one go
        boolean isBread = stack.getItem() instanceof BreadItem;
        if (stack.getItem() instanceof DoughItem || Roastable.is(stack) || isBread && !isAimingAtLoaf(location)) {
            if (!client) {
                place(player, stack, location);
            }
            return ItemInteractionResult.sidedSuccess(client);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    public static boolean isLighter(ItemStack stack) {
        return stack.is(Items.FIRE_CHARGE) || stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT);
    }

    /** Takes bread out, or lights the fire if that is what the player aims at. */
    public InteractionResult useHands(Player player, Vec3 location) {
        int spot = getLoafAt(location);
        boolean canLight = !lit && !fuel.isEmpty() && player.getMainHandItem().isEmpty();
        boolean atFire = StoneOvenBlock.toInside(worldPosition, getFacing(), location).z > FIRE_FROM_Z;
        if (spot < 0 && !canLight) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (canLight && (spot < 0 || atFire)) {
                light();
            } else {
                take(player, spot);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void addFuel(Player player, ItemStack stack) {
        if (fuel.size() < MAX_FUEL) {
            // Never 0, whatever another mod puts in the tag
            fuel.add(new Fuel(stack.copyWithCount(1), Math.max(1, stack.getBurnTime(null)) * BURN_TIME));
            stack.consume(1, player);
            play(SoundEvents.WOOD_PLACE, 0.7F, 0.8F);
            if (!lit && isHotEnough()) {
                light();
            }
            sync();
        }
        hint(player, "fuel", fuel.size(), MAX_FUEL);
    }

    private void light() {
        lit = true;
        play(SoundEvents.FLINTANDSTEEL_USE, 0.8F, 0.9F);
        sync();
    }

    private void place(Player player, ItemStack stack, Vec3 location) {
        long now = level.getGameTime();
        if (now - lastTaken < PUT_BACK_DELAY) {
            lastTaken = now;
            return;
        }
        Loaf loaf = createLoaf(stack);
        if (loaf == null) {
            hint(player, "wrong_dough");
            return;
        }
        int spot = getSpotFor(stack, location);
        if (spot < 0) {
            hint(player, "full");
            return;
        }
        remembered.removeIf(taken -> now - taken.time > MEMORY);
        remembered.stream().filter(taken -> ItemStack.isSameItemSameComponents(taken.item, stack)).findFirst().ifPresent(taken -> {
            loaf.baked = taken.baked;
            remembered.remove(taken);
        });
        loaves[spot] = loaf;
        placedAt[spot] = now;
        stack.consume(loaf.dough.getCount(), player);
        play(SoundEvents.WOOL_PLACE, 0.6F, 1.2F);
        if (!isHotEnough() && !lit) {
            player.displayClientMessage(Component.translatable("overlay.bakersbounty.oven.too_cool"), true);
        }
        sync();
    }

    private void take(Player player, int spot) {
        Loaf loaf = loaves[spot];
        ItemStack item = loaf.getItem();
        Vec3 at = getPosition(getSpotX(spot), 0.4, getSpotZ(spot));
        loaves[spot] = null;
        lastTaken = level.getGameTime();
        if (loaf.baked > 0) {
            remembered.addFirst(new Remembered(item.copy(), loaf.baked, lastTaken));
            if (remembered.size() > MAX_REMEMBERED) {
                remembered.removeLast();
            }
        }
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
        } else {
            player.getInventory().placeItemBackInInventory(item);
        }
        play(SoundEvents.ITEM_PICKUP, 0.3F, 1.1F);
        if (!loaf.isRaw() && level instanceof ServerLevel server) {
            play(SoundEvents.CAMPFIRE_CRACKLE, 0.9F, 1.9F);
            server.sendParticles(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, 5, 0.06, 0.04, 0.06, 0.01);
        }
        sync();
    }

    public void dropContents() {
        for (Loaf loaf : loaves) {
            if (loaf != null) {
                drop(loaf.getItem());
            }
        }
        // The burning piece is lost
        fuel.stream().skip(lit ? 1 : 0).forEach(piece -> drop(piece.item));
    }

    private void drop(ItemStack stack) {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack.copy());
    }

    private static void hint(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.bakersbounty.oven." + key, args), true);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (!level.isClientSide) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    private void sync() {
        outline = null;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    // --- Saving ----------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Lit", lit);
        tag.putFloat("Heat", heat);
        ListTag fuelTag = new ListTag();
        for (Fuel piece : fuel) {
            CompoundTag saved = new CompoundTag();
            saved.put("Item", piece.item.save(registries));
            saved.putInt("Left", piece.left);
            fuelTag.add(saved);
        }
        tag.put("Fuel", fuelTag);
        ListTag loavesTag = new ListTag();
        for (int spot = 0; spot < SPOTS; spot++) {
            Loaf loaf = loaves[spot];
            if (loaf != null) {
                CompoundTag saved = new CompoundTag();
                saved.putInt("Spot", spot);
                saved.put("Dough", loaf.dough.save(registries));
                saved.put("Bread", loaf.bread.save(registries));
                saved.putInt("Time", loaf.time);
                saved.putFloat("Baked", loaf.baked);
                loavesTag.add(saved);
            }
        }
        tag.put("Loaves", loavesTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        heat = Mth.clamp(tag.getFloat("Heat"), 0, 1);
        fuel.clear();
        for (Tag entry : tag.getList("Fuel", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            ItemStack.parse(registries, saved.getCompound("Item")).ifPresent(item -> fuel.add(new Fuel(item, saved.getInt("Left"))));
        }
        lit = tag.getBoolean("Lit") && !fuel.isEmpty();

        Loaf[] before = loaves.clone();
        Arrays.fill(loaves, null);
        for (Tag entry : tag.getList("Loaves", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            int spot = saved.getInt("Spot");
            ItemStack dough = ItemStack.parseOptional(registries, saved.getCompound("Dough"));
            ItemStack bread = ItemStack.parseOptional(registries, saved.getCompound("Bread"));
            if (spot >= 0 && spot < SPOTS && (dough.getItem() instanceof DoughItem || Roastable.is(dough)) && !bread.isEmpty()) {
                loaves[spot] = new Loaf(dough, bread, Math.max(1, saved.getInt("Time")), saved.getFloat("Baked"));
                // New ones slide in
                if (before[spot] == null && level != null && level.isClientSide) {
                    placedAt[spot] = level.getGameTime();
                }
            }
        }
        outline = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
