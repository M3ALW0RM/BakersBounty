package com.mcmodders.foodways.stew;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.IngredientSack;
import com.mcmodders.foodways.Weight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A cauldron on a campfire, and stew being made in it by hand: pour water, drop ingredients into it, stir them over the fire, let it
 * simmer, serve with bowls. More can go in until it is ready, and then takes a little more stirring and simmering.
 */
public class StewPotBlockEntity extends BlockEntity {

    /** As in a cauldron: a bucket fills it, a bottle holds one. */
    public static final int MAX_WATER = LayeredCauldronBlock.MAX_FILL_LEVEL;
    public static final int BOWLS_PER_WATER = 2;
    /** Each is one portion for every bowl. The same ingredient can go in more than once. */
    public static final int MAX_ADDITIONS = Dish.MAX_INGREDIENTS;
    public static final int STIRS_PER_ADDITION = 2;

    /** About as long as a loaf bakes. Only while the fire burns. */
    public static final int SIMMER_TICKS = 600;
    /** How much of the simmering is left to do again when something is added later. */
    private static final int SIMMER_AGAIN_TICKS = SIMMER_TICKS / 2;
    /** How far stirring alone brings an ingredient. Simmering does the rest. */
    private static final float STIRRED_SHARE = 0.7F;

    private static final int STIR_COOLDOWN = 4;
    /** So that a player who is still stirring when it is ready doesn't start a meal with that. */
    private static final int STIRRING_TICKS = 10;
    /** So that holding use doesn't empty the hand at once. */
    private static final int ADD_COOLDOWN = 10;
    private static final int STIRRED = 1;
    private static final int LONG_AGO = 1000;

    /** One ingredient in the pot. */
    private static class Addition {
        final Dish.Ingredient ingredient;
        /** What the player gave for it, until it is stirred in. */
        List<ItemStack> used;
        /** How far it is cooked, from 0 to 1. Only for the picture. */
        float cooked;

        Addition(Dish.Ingredient ingredient, List<ItemStack> used, float cooked) {
            this.ingredient = ingredient;
            this.used = used;
            this.cooked = cooked;
        }

        /** Moves it closer to this, so that it gets there in this many equal steps. */
        void cookTowards(float goal, int steps) {
            cooked += Math.max(goal - cooked, 0) / Math.max(steps, 1);
        }
    }

    private final List<Addition> additions = new ArrayList<>();
    private int water;
    private int bowls;
    private int stirs;
    private int simmered;
    private long stirredAt = -LONG_AGO;

    // Only for the picture, on the client
    private long addedAt = -LONG_AGO;
    private float angle;
    private float angleBefore;
    private float spin;

    public StewPotBlockEntity(BlockPos pos, BlockState state) {
        super(Foodways.STEW_POT_ENTITY.get(), pos, state);
    }

    /** How much water went into it, whatever has become of that. */
    public int getWater() {
        return water;
    }

    /** How many bowls are left in it. */
    public int getBowls() {
        return bowls;
    }

    public int getMaxBowls() {
        return water * BOWLS_PER_WATER;
    }

    /** Whether there is something in it that still has to be stirred or to simmer. */
    public boolean isCooking() {
        return !additions.isEmpty() && !isReady();
    }

    public int getStirs() {
        return stirs;
    }

    public int getStirsNeeded() {
        return additions.size() * STIRS_PER_ADDITION;
    }

    public boolean isReady() {
        return isStirred() && simmered >= SIMMER_TICKS;
    }

    public boolean isStirred() {
        return !additions.isEmpty() && stirs >= getStirsNeeded();
    }

    /** Whether there is still time and room for another ingredient. */
    public boolean takesIngredients() {
        return !isReady() && additions.size() < MAX_ADDITIONS;
    }

    /** How far it has simmered, from 0 to 1. */
    public float getSimmered() {
        return (float) simmered / SIMMER_TICKS;
    }

    /** Whether using an empty hand on it is still part of cooking. */
    boolean takesStirring() {
        return isCooking() || !additions.isEmpty() && level.getGameTime() - stirredAt < STIRRING_TICKS;
    }

    /** What each bowl gets, in the order it went in. */
    public Dish getDish() {
        return new Dish(additions.stream().map(addition -> addition.ingredient).toList());
    }

    public int getAdditions() {
        return additions.size();
    }

    /** How far the ingredient with this number is cooked, from 0 to 1. Every stir changes all of them a little. */
    public float getCooked(int addition) {
        return additions.get(addition).cooked;
    }

    /** How high it stands in the block, from 0 to 1. */
    public float getSurface() {
        return (9F + bowls) / 16;
    }

    // --- Cooking -----------------------------------------------------------------------------------------------------

    /** Pours or adds this, or serves stew into it. Returns false if it has nothing to do with stew. */
    boolean use(Player player, InteractionHand hand, ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET) || isWaterBottle(stack)) {
            if (!level.isClientSide) {
                pour(player, hand, stack);
            }
            return true;
        }
        if (stack.is(Items.BUCKET) && additions.isEmpty() && water == MAX_WATER) {
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
                play(SoundEvents.BUCKET_FILL, 1, 1);
                empty();
                sync();
            }
            return true;
        }
        boolean bowl = stack.is(Items.BOWL) && !additions.isEmpty();
        ItemStack ingredient = IngredientSack.open(stack);
        if (!bowl && !Stewing.isIngredient(ingredient)) {
            return false;
        }
        if (level.isClientSide || player.getCooldowns().isOnCooldown(stack.getItem())) {
            return true;
        }
        if (bowl) {
            serve(player, hand, stack);
            return true;
        }
        Component problem = getProblemAdding(player, ingredient);
        if (problem == null) {
            add(player, stack, ingredient);
        } else {
            player.displayClientMessage(problem, true);
        }
        return true;
    }

    private static boolean isWaterBottle(ItemStack stack) {
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }

    private void pour(Player player, InteractionHand hand, ItemStack stack) {
        if (!additions.isEmpty()) {
            hint(player, "water_first");
            return;
        }
        if (water >= MAX_WATER) {
            return;
        }
        boolean bucket = stack.is(Items.WATER_BUCKET);
        water = bucket ? MAX_WATER : water + 1;
        bowls = getMaxBowls();
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE)));
        play(bucket ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY, 1, 1);
        sync();
    }

    private void empty() {
        additions.clear();
        water = 0;
        bowls = 0;
        stirs = 0;
        simmered = 0;
    }

    /** Why this ingredient can't go in now, or null if it can. The client asks too, to show it ahead of time. */
    @Nullable
    public Component getProblemAdding(Player player, ItemStack stack) {
        if (water == 0) {
            return message("water_first");
        }
        if (isReady()) {
            return message("too_late");
        }
        if (additions.size() >= MAX_ADDITIONS) {
            return message("full", MAX_ADDITIONS, MAX_ADDITIONS);
        }
        if (Dumpling.is(stack)) {
            int items = Dumpling.getItemsFor(getMaxBowls());
            return stack.getCount() < items && !player.hasInfiniteMaterials() ? message("more_dumplings", items, stack.getHoverName()) : null;
        }
        int needed = getGrams(stack);
        return Weight.available(player, stack) < needed && !player.hasInfiniteMaterials()
                ? message("more_ingredient", Weight.describe(needed), stack.getHoverName()) : null;
    }

    /** How much of this ingredient the whole pot takes at a time. */
    public int getGrams(ItemStack ingredient) {
        return FoodIngredient.get(ingredient).gramsFor(getMaxBowls());
    }

    /** What the dish would be with this in it too. */
    public Dish getDishWith(ItemStack stack) {
        return getDish().with(Stewing.toIngredient(stack));
    }

    /** @param ingredient what is held, or what is in it if it is a sack */
    private void add(Player player, ItemStack held, ItemStack ingredient) {
        ItemStack looks = ingredient.copyWithCount(1);
        Item item = held.getItem();
        List<ItemStack> used = held.getItem() instanceof IngredientSack sack ? sack.pour(player, held, getGrams(ingredient)) : take(player, held);
        additions.add(new Addition(Stewing.toIngredient(looks), used, 0));
        simmered = Math.min(simmered, SIMMER_TICKS - SIMMER_AGAIN_TICKS);
        player.getCooldowns().addCooldown(item, ADD_COOLDOWN);
        play(SoundEvents.PLAYER_SPLASH, 0.25F, 1.3F + level.random.nextFloat() * 0.3F);
        particles(ParticleTypes.SPLASH, 12, 0);
        particles(new ItemParticleOption(ParticleTypes.ITEM, looks), 4, 0.04);
        sync();
    }

    /** Uses up what goes in at a time, and returns it. */
    private List<ItemStack> take(Player player, ItemStack stack) {
        if (!Dumpling.is(stack)) {
            return Weight.take(player, stack, getGrams(stack));
        }
        int items = Dumpling.getItemsFor(getMaxBowls());
        ItemStack used = stack.copyWithCount(items);
        stack.consume(items, player);
        return List.of(used);
    }

    void stir() {
        if (additions.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now - stirredAt < STIR_COOLDOWN) {
            return;
        }
        stirredAt = now;
        level.blockEvent(worldPosition, getBlockState().getBlock(), STIRRED, 0);
        play(SoundEvents.GENERIC_SWIM, 0.25F, 1.1F + level.random.nextFloat() * 0.3F);
        if (isStirred() || !getBlockState().getValue(StewPotBlock.LIT)) {
            return;
        }
        for (Addition addition : additions) {
            addition.cookTowards(STIRRED_SHARE, getStirsNeeded() - stirs);
            // It can't be taken apart again
            addition.used = List.of();
        }
        stirs++;
        sync();
    }

    /** Simmers. Runs the same on both sides, so that the picture changes smoothly without updates. */
    void tick() {
        if (level.isClientSide) {
            animate();
        }
        if (!isStirred() || isReady() || !getBlockState().getValue(StewPotBlock.LIT)) {
            return;
        }
        additions.forEach(addition -> addition.cookTowards(1, SIMMER_TICKS - simmered));
        simmered++;
        if (level.isClientSide) {
            return;
        }
        level.blockEntityChanged(worldPosition);
        if (isReady()) {
            play(SoundEvents.BREWING_STAND_BREW, 0.4F, 1.3F);
            particles(ParticleTypes.WHITE_SMOKE, 8, 0.02);
            sync();
        }
    }

    private void serve(Player player, InteractionHand hand, ItemStack bowl) {
        if (!isReady()) {
            if (isStirred()) {
                hint(player, "simmering");
            } else {
                hint(player, "stirring", stirs, getStirsNeeded());
            }
            return;
        }
        player.setItemInHand(hand, ItemUtils.createFilledResult(bowl, player, StewItem.of(level, getDish()), false));
        play(SoundEvents.BOTTLE_FILL, 0.8F, 0.8F);
        bowls--;
        if (bowls <= 0) {
            empty();
        }
        sync();
    }

    /** Whether the cauldron can be taken off the fire, which is until something in it has been stirred. */
    boolean canLift() {
        return stirs == 0;
    }

    /** Drops what hasn't been stirred in yet. */
    void dropRaw() {
        for (Addition addition : additions) {
            addition.used.forEach(stack -> Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack));
        }
        additions.clear();
    }

    // --- How it moves, on the client ---------------------------------------------------------------------------------

    /** Turns with every stir and slowly comes to rest. */
    private void animate() {
        angleBefore = angle;
        angle += spin;
        spin *= 0.9F;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != STIRRED) {
            return super.triggerEvent(id, param);
        }
        if (level.isClientSide) {
            spin = Math.min(spin + 13, 26);
        }
        return true;
    }

    /** How far it has been turned by stirring, in degrees. */
    public float getAngle(float partialTick) {
        return Mth.lerp(partialTick, angleBefore, angle);
    }

    public float getTicksSinceAdded(float partialTick) {
        return level.getGameTime() - addedAt + partialTick;
    }

    // --- Helpers -----------------------------------------------------------------------------------------------------

    private void hint(Player player, String key, Object... args) {
        player.displayClientMessage(message(key, args), true);
    }

    private static Component message(String key, Object... args) {
        return Component.translatable("message.foodways.stew." + key, args);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void particles(ParticleOptions particle, int count, double speed) {
        if (level instanceof ServerLevel server) {
            server.sendParticles(particle, worldPosition.getX() + 0.5, worldPosition.getY() + getSurface() + 0.05, worldPosition.getZ() + 0.5,
                    count, 0.15, 0.02, 0.15, speed);
        }
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Water", water);
        tag.putInt("Bowls", bowls);
        tag.putInt("Stirs", stirs);
        tag.putInt("Simmered", simmered);
        ListTag list = new ListTag();
        for (Addition addition : additions) {
            CompoundTag saved = new CompoundTag();
            saved.put("Ingredient", Dish.Ingredient.CODEC.encodeStart(NbtOps.INSTANCE, addition.ingredient).getOrThrow());
            ListTag used = new ListTag();
            addition.used.forEach(stack -> used.add(stack.save(registries)));
            saved.put("Used", used);
            saved.putFloat("Cooked", addition.cooked);
            list.add(saved);
        }
        tag.put("Additions", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int before = additions.size();
        water = Math.clamp(tag.getInt("Water"), 0, MAX_WATER);
        bowls = Math.clamp(tag.getInt("Bowls"), 0, getMaxBowls());
        stirs = Math.max(tag.getInt("Stirs"), 0);
        simmered = Math.clamp(tag.getInt("Simmered"), 0, SIMMER_TICKS);
        additions.clear();
        for (Tag entry : tag.getList("Additions", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            List<ItemStack> used = new ArrayList<>();
            saved.getList("Used", Tag.TAG_COMPOUND).forEach(stack -> ItemStack.parse(registries, stack).ifPresent(used::add));
            Dish.Ingredient.CODEC.parse(NbtOps.INSTANCE, saved.get("Ingredient")).result()
                    .filter(ingredient -> additions.size() < MAX_ADDITIONS)
                    .ifPresent(ingredient -> additions.add(new Addition(ingredient, used, Mth.clamp(saved.getFloat("Cooked"), 0, 1))));
        }
        if (level != null && level.isClientSide && additions.size() > before) {
            addedAt = level.getGameTime();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
