package com.mcmodders.bakersbounty.blockentities;

import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.bakersbounty.dough.Starter;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.SickleItem;
import com.mcmodders.bakersbounty.items.StarterItem;
import com.mcmodders.bakersbounty.items.WaterBowlItem;
import com.mcmodders.bakersbounty.menu.ScoringMenu;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.foodways.ChoppedItem;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.SlowClock;
import com.mcmodders.foodways.Weight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Dough being made by hand: heap flour, pour water into it, drop in ingredients, knead, shape, pick it up. With starter
 * in it, it rises from when it is shaped until it is picked up.
 * Everything is counted in balls, the amount that {@link Flour#PER_BALL} flour and a quarter bowl of water make.
 */
public class DoughBlockEntity extends BlockEntity {

    /** A full bowl of water's worth, which is also what one big flatbread takes. */
    public static final int MAX_BALLS = 4;
    /**
     * From here on it holds together, so it can be shaped. Shaping it before it is smooth makes rustic bread. How many
     * presses make it smooth is up to the grains (see Blend).
     */
    public static final int KNEADS_TO_HOLD = 2;
    /** Different ingredients, besides the flour. */
    public static final int MAX_ADDITIONS = 2;
    /** The same as holding use repeats, so no press is lost when tapping quickly. */
    private static final int KNEAD_COOLDOWN = 4;
    private static final int LONG_AGO = 1000;

    /** The last thing done to the dough, which the renderer animates. */
    public enum Action { NONE, FLOUR, WATER, STARTER, ADD, KNEAD, SHAPE, SET_DOWN, SCORE }

    /** @param used the items it took, to give back if the block breaks */
    private record Addition(Dish.Ingredient ingredient, List<ItemStack> used) {
    }

    private Grind grind = Grind.GRITTY;
    private Blend blend = Blend.WHEAT;
    /** The grain of each ball's flour, in the order it was heaped up. Empty if the dough was set down here. */
    private final List<Grain> heaped = new ArrayList<>();
    private int balls = 1;
    private int water;
    private int kneads;
    private final List<Addition> additions = new ArrayList<>();
    private DoughShape shape = DoughShape.BALL;
    private boolean big;
    /** How many of that shape there are, or 0 before it is shaped. */
    private int pieces;
    @Nullable
    private Scoring scoring;
    private boolean starter;
    /** See Rise. */
    private float risen;
    private final SlowClock clock = new SlowClock();
    private int ticksToFeelWarmth;
    private boolean warm;
    private long lastHeld;

    private Action lastAction = Action.NONE;
    private Direction kneadDirection = Direction.NORTH;
    private int waterBeforePour;
    // In this side's game time. Not saved, since it only matters for the animation
    private long lastActionTime = -LONG_AGO;

    public DoughBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DOUGH.get(), pos, state);
    }

    public Grind getGrind() {
        return grind;
    }

    /** The grains in it. */
    public Blend getBlend() {
        return blend;
    }

    public List<Grain> getHeaped() {
        return heaped;
    }

    /** What the blend would be with a ball's worth of this grain on top. */
    public Blend getBlendWith(Grain grain) {
        List<Grain> grains = new ArrayList<>(heaped);
        grains.add(grain);
        return Blend.of(grains);
    }

    public int getBalls() {
        return balls;
    }

    public int getWater() {
        return water;
    }

    /** How much water there was before the last pour. */
    public int getWaterBeforePour() {
        return waterBeforePour;
    }

    public int getKneads() {
        return kneads;
    }

    /** The ingredients in it besides the flour, in the order they went in. */
    public List<Dish.Ingredient> getAdditions() {
        return additions.stream().map(Addition::ingredient).toList();
    }

    /** The flour and everything added to it, or null if that is only flour that tastes of nothing. */
    @Nullable
    public Dish getDish() {
        Dish dish = getFlourWithAdditions();
        return additions.isEmpty() && dish.flavors().isEmpty() ? null : dish;
    }

    /** What the dish would be with this in it too. */
    public Dish getDishWith(ItemStack stack) {
        return getFlourWithAdditions().with(Dish.Ingredient.of(stack));
    }

    private Dish getFlourWithAdditions() {
        Dish dish = Dish.of(blend.getFlours());
        for (Addition addition : additions) {
            dish = dish.with(addition.ingredient);
        }
        return dish;
    }

    public DoughShape getShape() {
        return shape;
    }

    /** Whether this was shaped into one big flatbread rather than several small ones. */
    public boolean isBig() {
        return big;
    }

    /** How many there are of the shape it has. */
    public int getPieces() {
        return pieces;
    }

    /** The pattern cut into it, or null. */
    @Nullable
    public Scoring getScoring() {
        return scoring;
    }

    /** Whether a pattern can be cut into it. */
    public boolean canScore() {
        return shape.isLoaf() && scoring == null;
    }

    public boolean hasStarter() {
        return starter;
    }

    /** How far it has risen (see Rise). */
    public float getRisen() {
        return risen;
    }

    public boolean isRising() {
        return starter && isShaped() && risen < Rise.TANGY.getFrom();
    }

    /** Whether there is a warm oven nearby, which makes it rise faster. */
    public boolean isWarm() {
        return warm;
    }

    public Action getLastAction() {
        return lastAction;
    }

    public Direction getKneadDirection() {
        return kneadDirection;
    }

    /** Ticks since the last action, as seen on this side. */
    public float getTicksSinceAction(float partialTick) {
        return level == null ? Float.MAX_VALUE : level.getGameTime() - lastActionTime + partialTick;
    }

    public boolean isShaped() {
        return shape != DoughShape.BALL;
    }

    public boolean isSmooth() {
        return kneads >= blend.getKneads();
    }

    public boolean canShape() {
        return !isShaped() && kneads >= KNEADS_TO_HOLD;
    }

    /** What this would be as dough now. */
    public ItemStack getContents() {
        return isShaped() ? getDough(shape, big).copyWithCount(pieces) : getDough(shape, big);
    }

    /** One of the flour that there is most of. */
    public ItemStack getFlour() {
        return blend.getGrains().getFirst().getFlour(grind, 1);
    }

    /** All of this dough in the given shape. */
    public ItemStack getDough(DoughShape shape, boolean big) {
        return new DoughTraits(blend, !isSmooth(), getDish(), starter ? Rise.toPercent(risen) : null, scoring)
                .applyTo(new ItemStack(DoughItem.get(grind, shape, big), balls * 2 / shape.getHalves(big)));
    }

    public ItemInteractionResult useItem(Player player, InteractionHand hand, ItemStack stack) {
        boolean client = player.level().isClientSide;
        if (stack.getItem() instanceof SickleItem && canScore()) {
            if (!client) {
                player.openMenu(new SimpleMenuProvider((id, inventory, user) -> new ScoringMenu(id, inventory, worldPosition, hand),
                        Component.translatable("screen.bakersbounty.scoring")), data -> data.writeBlockPos(worldPosition).writeEnum(hand));
            }
            return ItemInteractionResult.sidedSuccess(client);
        }
        if (stack.isEmpty() || isShaped()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (stack.getItem() instanceof FlourItem) {
            Component problem = getProblemAddingFlour(player, stack);
            if (problem != null) {
                if (!client) {
                    player.displayClientMessage(problem, true);
                }
            } else if (balls >= MAX_BALLS) {
                status(player);
            } else if (!client) {
                addFlour(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(client);
        }

        if (stack.getItem() instanceof StarterItem) {
            if (starter) {
                hint(player, "starter");
            } else if (!client) {
                Component problem = getProblemAddingStarter(player, stack);
                if (problem == null) {
                    addStarter(player, stack);
                } else {
                    player.displayClientMessage(problem, true);
                }
            }
            return ItemInteractionResult.sidedSuccess(client);
        }

        boolean bucket = stack.is(Items.WATER_BUCKET);
        if (bucket || stack.getItem() instanceof WaterBowlItem) {
            if (water >= balls) {
                hint(player, "empty_hand");
            } else if (!client) {
                if (blend.holdsTogether()) {
                    pour(player, hand, stack, bucket);
                } else {
                    player.displayClientMessage(tooMuch(Grain.CHESTNUT), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(client);
        }

        if (isAddition(stack)) {
            if (hasAddition(stack)) {
                // Holding use gets here right after adding it
                status(player);
            } else if (!client) {
                Component problem = getProblemAdding(player, stack);
                if (problem == null) {
                    add(player, hand, stack);
                } else {
                    player.displayClientMessage(problem, true);
                }
            }
            return ItemInteractionResult.sidedSuccess(client);
        }

        // Without this, a held block would be placed against the dough
        if (hand == InteractionHand.MAIN_HAND) {
            if (stack.is(ItemTags.MEAT) || stack.is(ItemTags.FISHES)) {
                hint(player, "no_meat");
            } else if (water < balls) {
                status(player);
            } else {
                hint(player, "empty_hand");
            }
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Tells the player when they hold less flour than a ball takes. */
    public static boolean hasEnoughFlour(Player player, ItemStack stack) {
        if (stack.getCount() >= Grain.FLOUR_PER_BALL || player.hasInfiniteMaterials()) {
            return true;
        }
        hint(player, "more_flour", Grain.FLOUR_PER_BALL);
        return false;
    }

    /** Why this flour can't go on the heap now, or null if it can or the heap is full. The client asks too. */
    @Nullable
    public Component getProblemAddingFlour(Player player, ItemStack stack) {
        if (kneads > 0) {
            return message("empty_hand");
        }
        if (Grind.of(stack) != grind) {
            return message("other_grind");
        }
        if (starter || !additions.isEmpty()) {
            return message("flour_first");
        }
        Grain grain = ((FlourItem) stack.getItem()).getGrain();
        if (balls < MAX_BALLS && !hasRoomFor(grain)) {
            return tooMuch(grain);
        }
        return balls >= MAX_BALLS || stack.getCount() >= Grain.FLOUR_PER_BALL || player.hasInfiniteMaterials()
                ? null : message("more_flour", Grain.FLOUR_PER_BALL);
    }

    /** A heap can start with flour that has no gluten, as long as there is room left for enough of one that has. */
    private boolean hasRoomFor(Grain grain) {
        return grain.hasGluten() || (heaped.stream().anyMatch(Grain::hasGluten)
                ? getBlendWith(grain).holdsTogether() : heaped.size() < MAX_BALLS / 2);
    }

    /** Doesn't say how much is too much, which is for the player to find out (Benji's call). */
    private static Component tooMuch(Grain grain) {
        return message("too_much", grain.getName());
    }

    /** Heaps one ball's flour from the stack onto what is here. Server side. */
    public void addFlour(Player player, ItemStack stack) {
        Grain grain = ((FlourItem) stack.getItem()).getGrain();
        grind = Grind.of(stack);
        heaped.add(grain);
        blend = Blend.of(heaped);
        balls = heaped.size();
        stack.consume(Grain.FLOUR_PER_BALL, player);
        act(Action.FLOUR);
        play(SoundEvents.SAND_PLACE, 0.6F, 1.3F);
        particles(new ItemParticleOption(ParticleTypes.ITEM, grain.getFlour(grind, 1)), 8, 0.3);
        status(player);
    }

    private void pour(Player player, InteractionHand hand, ItemStack stack, boolean bucket) {
        waterBeforePour = water;
        if (bucket) {
            water = balls;
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
        } else {
            // One portion at a time, so a half-empty bowl pours what it has
            ItemStack bowl = stack;
            while (water < balls && bowl.getItem() instanceof WaterBowlItem) {
                water++;
                if (player.hasInfiniteMaterials()) {
                    continue;
                }
                bowl = WaterBowlItem.pour(bowl);
            }
            player.setItemInHand(hand, bowl);
        }
        act(Action.WATER);
        play(bucket ? SoundEvents.BUCKET_EMPTY : SoundEvents.BOTTLE_EMPTY, 0.8F, 1.0F);
        particles(ParticleTypes.SPLASH, 12, 0.2);
        status(player);
    }

    /** Whether this is an ingredient that belongs in bread. Meat and fish don't, whichever mod they come from. */
    public static boolean isAddition(ItemStack stack) {
        ItemStack whole = ChoppedItem.getWhole(stack).getDefaultInstance();
        return Weight.of(stack) > 0 && !(whole.getItem() instanceof StarterItem) && !(whole.getItem() instanceof FlourItem)
                && FoodIngredient.get(whole) != null && !whole.is(ItemTags.MEAT) && !whole.is(ItemTags.FISHES);
    }

    /** Also if it is another variety. */
    public boolean hasAddition(ItemStack stack) {
        ResourceLocation id = Dish.Ingredient.of(stack).id();
        return getAdditions().stream().anyMatch(ingredient -> ingredient.id().equals(id));
    }

    /** Why this ingredient can't go in now, or null if it can. The client asks too, to show it ahead of time. */
    @Nullable
    public Component getProblemAdding(Player player, ItemStack stack) {
        if (kneads > 0) {
            return message("too_late");
        }
        if (water < balls) {
            return message("dry_for_ingredients", water, balls);
        }
        if (additions.size() >= MAX_ADDITIONS) {
            return message("ingredients_full", MAX_ADDITIONS, MAX_ADDITIONS);
        }
        int needed = getGrams(stack);
        return Weight.available(player, stack) < needed && !player.hasInfiniteMaterials()
                ? message("more_ingredient", Weight.describe(needed), stack.getHoverName()) : null;
    }

    /** How much of this ingredient all of the dough takes. */
    public int getGrams(ItemStack ingredient) {
        return FoodIngredient.get(ingredient).gramsFor(balls);
    }

    /** Why starter can't go in now, or null if it can. The client asks too. */
    @Nullable
    public Component getProblemAddingStarter(Player player, ItemStack stack) {
        if (kneads > 0) {
            return message("too_late");
        }
        if (water < balls) {
            return message("dry_for_ingredients", water, balls);
        }
        Starter held = StarterItem.get(stack);
        return held.getPortions() < balls && !player.hasInfiniteMaterials() ? message("more_starter", balls, held.describe()) : null;
    }

    private void addStarter(Player player, ItemStack stack) {
        starter = true;
        if (!player.hasInfiniteMaterials()) {
            stack.set(ModDataComponents.STARTER.get(), StarterItem.get(stack).take(balls));
        }
        act(Action.STARTER);
        play(SoundEvents.HONEY_BLOCK_SLIDE, 0.7F, 1.2F);
        hint(player, "starter");
    }

    /** Drops an ingredient into the well, enough for all of the dough. */
    private void add(Player player, InteractionHand hand, ItemStack stack) {
        ItemStack container = stack.getCraftingRemainingItem();
        ItemStack piece = stack.copyWithCount(1);
        int before = stack.getCount();
        additions.add(new Addition(Dish.Ingredient.of(stack), Weight.take(player, stack, getGrams(stack))));
        int emptied = before - stack.getCount();
        if (!container.isEmpty() && emptied > 0) {
            container.setCount(emptied);
            // What is left over may be there by now
            if (player.getItemInHand(hand).isEmpty()) {
                player.setItemInHand(hand, container);
            } else {
                player.getInventory().placeItemBackInInventory(container);
            }
        }
        act(Action.ADD);
        play(SoundEvents.COMPOSTER_FILL, 0.8F, 1.2F);
        particles(new ItemParticleOption(ParticleTypes.ITEM, piece), 6, 0.2);
        status(player);
    }

    /** Using it with nothing useful in hand: kneads the dough, or picks it up once it is shaped. */
    public InteractionResult useHands(Player player) {
        boolean client = player.level().isClientSide;
        if (isShaped()) {
            if (!client && !isStillHeld()) {
                pickUp(player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (water < balls) {
            hint(player, "dry", water, balls);
            return InteractionResult.CONSUME;
        }
        if (lastAction == Action.KNEAD && getTicksSinceAction(0) < KNEAD_COOLDOWN) {
            return InteractionResult.CONSUME;
        }
        if (!client) {
            knead(player);
        }
        return InteractionResult.sidedSuccess(client);
    }

    /** Whether use has been held since this was set down. */
    private boolean isStillHeld() {
        long now = level.getGameTime();
        if (now - lastHeld >= StarterBlockEntity.HELD_DELAY) {
            return false;
        }
        lastHeld = now;
        return true;
    }

    private void knead(Player player) {
        kneads = Math.min(kneads + 1, blend.getKneads());
        kneadDirection = player.getDirection();
        act(Action.KNEAD);
        // Lower and stickier for soft dough, and higher the smoother it is
        float softness = blend.getSoftness();
        play(SoundEvents.SLIME_SQUISH_SMALL, 0.5F, 0.6F - 0.1F * softness + 0.42F * kneads / blend.getKneads());
        if (softness > 0) {
            play(SoundEvents.HONEY_BLOCK_STEP, 0.6F * softness, 0.8F);
        }
        if (!isSmooth()) {
            particles(new ItemParticleOption(ParticleTypes.ITEM, getFlour()), 4, 0.25);
        }
        hint(player, isSmooth() ? "smooth" : canShape() ? "rustic" : "kneading",
                kneads, blend.getKneads(), Component.keybind("key.use"));
    }

    /** Shapes the dough where it lies, or picks it up as balls. Server side; does nothing if it isn't possible any more. */
    public void shapeInto(Player player, DoughShape shape, boolean big) {
        DoughShaping.Plan plan = DoughShaping.plan(player, this, shape, big);
        if (!plan.isPossible()) {
            return;
        }
        DoughShaping.takeSticks(player, plan.sticksUsed());
        if (shape == DoughShape.BALL) {
            pickUp(player);
            return;
        }
        pieces = balls * 2 / shape.getHalves(big);
        this.shape = shape;
        this.big = big;
        clock.start(level);
        act(Action.SHAPE);
        play(SoundEvents.SLIME_SQUISH, 0.5F, 0.9F);
        // With starter in it, the text at the crosshair says how it is rising
        if (!starter) {
            player.displayClientMessage(shape.getBakingPlace(), true);
        }
    }

    /** Cuts this pattern into every loaf here. Server side. */
    public void score(Scoring scoring) {
        this.scoring = scoring;
        act(Action.SCORE);
        play(SoundEvents.PUMPKIN_CARVE, 0.7F, 1.4F);
    }

    /** Puts as much of this shaped dough here as there is room for. Called right after placing the block. */
    public void setDown(Player player, ItemStack stack) {
        DoughItem dough = (DoughItem) stack.getItem();
        DoughTraits traits = DoughTraits.of(stack);
        pieces = Math.min(stack.getCount(), MAX_BALLS * 2 / dough.getHalves());
        grind = dough.getGrind();
        blend = traits.blend();
        shape = dough.getShape();
        big = dough.isBig();
        balls = countBalls();
        water = balls;
        kneads = traits.rustic() ? KNEADS_TO_HOLD : blend.getKneads();
        starter = true;
        risen = traits.getRisen();
        DoughTraits.getAdditions(traits.dish()).forEach(ingredient -> additions.add(new Addition(ingredient, List.of())));
        scoring = traits.scoring();
        stack.consume(pieces, player);
        clock.start(level);
        lastHeld = level.getGameTime();
        act(Action.SET_DOWN);
        play(SoundEvents.WOOL_PLACE, 0.6F, 1.2F);
    }

    /** An odd bun counts as a whole ball. */
    private int countBalls() {
        return (pieces * shape.getHalves(big) + 1) / 2;
    }

    /** Lets the dough rise. The same on both sides, and the server tells the client when it becomes something else. */
    public void tick() {
        if (!isRising()) {
            return;
        }
        if (--ticksToFeelWarmth < 0) {
            ticksToFeelWarmth = 20;
            warm = StoneOvenBlockEntity.isWarmNear(level, worldPosition);
        }
        int ticks = clock.advance(level);
        Rise before = Rise.at(risen);
        // The oven may have gone cold while nobody was here
        risen = Math.min(risen + (float) (ticks - 1 + (warm ? Rise.WARM_SPEED : 1)) / blend.getRiseTicks(), Rise.TANGY.getFrom());
        if (!level.isClientSide) {
            boolean changed = Rise.at(risen) != before;
            if (changed) {
                play(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.8F, 0.7F);
            }
            if (changed || ticks > 1) {
                sync();
            } else if (level.getGameTime() % 20 == 0) {
                setChanged();
            }
        }
    }

    private void pickUp(Player player) {
        ItemStack dough = getContents();
        if (starter && isShaped()) {
            StarterBlockEntity.pauseUse(player, dough);
        }
        // Cleared first, or removing the block would drop it as well
        balls = 0;
        level.removeBlock(worldPosition, false);
        play(SoundEvents.ITEM_PICKUP, 0.3F, 1.2F);
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, dough);
        } else {
            player.getInventory().placeItemBackInInventory(dough);
        }
    }

    /** Drops whatever is here when the block is broken. Whatever was poured is lost. */
    public void dropContents() {
        if (level != null && balls > 0) {
            if (kneads > 0) {
                drop(getContents());
            } else {
                for (Grain grain : blend.getGrains()) {
                    drop(grain.getFlour(grind, Collections.frequency(heaped, grain) * Grain.FLOUR_PER_BALL));
                }
                additions.stream().flatMap(addition -> addition.used.stream())
                        .filter(used -> !used.hasCraftingRemainingItem()).forEach(this::drop);
            }
        }
    }

    private void drop(ItemStack stack) {
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5, stack.copy());
    }

    public VoxelShape getOutline() {
        double radius = 4 + balls;
        double height = 2 + balls * 0.5;
        if (isShaped()) {
            radius = pieces * shape.getHalves(big) <= (shape.isLoaf() ? 4 : 2) && shape != DoughShape.TWIST ? 4 : 7;
            height = shape == DoughShape.LOAF || shape == DoughShape.LONG_LOAF ? 3 : shape == DoughShape.BUN ? 2 : shape == DoughShape.TWIST ? 2.5 : 1.5;
            if (starter && Rise.at(risen) == Rise.RISEN) {
                height += 1;
            }
        } else if (kneads > 0) {
            radius = 2.5 + balls * 0.75;
            height = 2.5 + balls * 0.5;
        }
        return Shapes.box(0.5 - radius / 16, 0, 0.5 - radius / 16, 0.5 + radius / 16, height / 16, 0.5 + radius / 16);
    }

    private void act(Action action) {
        lastAction = action;
        lastActionTime = level.getGameTime();
        sync();
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void particles(ParticleOptions particle, int count, double spread) {
        if (level instanceof ServerLevel server) {
            server.sendParticles(particle, worldPosition.getX() + 0.5, worldPosition.getY() + 0.25, worldPosition.getZ() + 0.5,
                    count, spread / 2, 0.05, spread / 2, 0.02);
        }
    }

    /** Shows how much flour and water there is, or the ingredients once there are any. */
    private void status(Player player) {
        if (additions.isEmpty()) {
            hint(player, water < balls ? "status" : "status_ready", balls, MAX_BALLS, water, balls);
        } else {
            hint(player, "status_ingredients", additions.size(), MAX_ADDITIONS, DishText.list(DoughTraits.getAddedItems(getDish())));
        }
    }

    /** Shows the state of the dough, or why nothing happened, above the hotbar. */
    private static void hint(Player player, String key, Object... args) {
        if (!player.level().isClientSide) {
            player.displayClientMessage(message(key, args), true);
        }
    }

    private static Component message(String key, Object... args) {
        return Component.translatable("message.bakersbounty.dough." + key, args);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Flour", grind.name());
        tag.put("Blend", Blend.CODEC.encodeStart(NbtOps.INSTANCE, blend).getOrThrow());
        ListTag heap = new ListTag();
        heaped.forEach(grain -> heap.add(StringTag.valueOf(grain.name())));
        tag.put("Heaped", heap);
        tag.putInt("Balls", balls);
        tag.putInt("Water", water);
        tag.putInt("Kneads", kneads);
        tag.putString("Shape", shape.name());
        tag.putBoolean("Big", big);
        tag.putInt("Pieces", pieces);
        if (scoring != null) {
            tag.putString("Scoring", scoring.name());
        }
        tag.putBoolean("Starter", starter);
        tag.putFloat("Risen", risen);
        clock.save(tag);
        ListTag added = new ListTag();
        for (Addition addition : additions) {
            CompoundTag saved = new CompoundTag();
            saved.put("Ingredient", Dish.Ingredient.CODEC.encodeStart(NbtOps.INSTANCE, addition.ingredient).getOrThrow());
            ListTag used = new ListTag();
            addition.used.forEach(stack -> used.add(stack.save(registries)));
            saved.put("Used", used);
            added.add(saved);
        }
        tag.put("Additions", added);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grind = readEnum(tag.getString("Flour"), Grind.values(), Grind.GRITTY);
        balls = Math.clamp(tag.getInt("Balls"), 1, MAX_BALLS);
        water = Math.clamp(tag.getInt("Water"), 0, balls);
        // Without these it is from before there was any flour but wheat
        blend = Blend.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("Blend")).result().orElse(Blend.WHEAT);
        heaped.clear();
        for (Tag grain : tag.getList("Heaped", Tag.TAG_STRING)) {
            heaped.add(readEnum(grain.getAsString(), Grain.values(), Grain.WHEAT));
        }
        kneads = Math.clamp(tag.getInt("Kneads"), 0, blend.getKneads());
        if (kneads == 0 && heaped.isEmpty()) {
            heaped.addAll(Collections.nCopies(balls, Grain.WHEAT));
        }
        shape = readEnum(tag.getString("Shape"), DoughShape.values(), DoughShape.BALL);
        big = tag.getBoolean("Big");
        // Dough from before there were buns doesn't say how many there are
        pieces = !isShaped() ? 0 : tag.getInt("Pieces") > 0 ? tag.getInt("Pieces") : Math.max(1, balls * 2 / shape.getHalves(big));
        scoring = readEnum(tag.getString("Scoring"), Scoring.values(), null);
        // Loaves from before there was starter get it now
        starter = tag.getBoolean("Starter") || shape.isLoaf();
        risen = Math.clamp(tag.getFloat("Risen"), 0, Rise.TANGY.getFrom());
        clock.load(tag);
        additions.clear();
        for (Tag added : tag.getList("Additions", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) added;
            if (!saved.contains("Ingredient")) {
                // From before ingredients were weighed, just the items
                ItemStack.parse(registries, saved).ifPresent(stack -> additions.add(new Addition(Dish.Ingredient.of(stack), List.of(stack))));
                continue;
            }
            List<ItemStack> used = new ArrayList<>();
            for (Tag stack : saved.getList("Used", Tag.TAG_COMPOUND)) {
                ItemStack.parse(registries, stack).ifPresent(used::add);
            }
            Dish.Ingredient.CODEC.parse(NbtOps.INSTANCE, saved.get("Ingredient")).result()
                    .ifPresent(ingredient -> additions.add(new Addition(ingredient, used)));
        }

        // Only in the tag sent to clients
        if (tag.contains("ActionAge") && level != null) {
            lastActionTime = level.getGameTime() - tag.getInt("ActionAge");
            lastAction = readEnum(tag.getString("LastAction"), Action.values(), Action.NONE);
            waterBeforePour = tag.getInt("WaterBeforePour");
            kneadDirection = Direction.from2DDataValue(tag.getInt("KneadDirection"));
        }
    }

    private static <T extends Enum<T>> T readEnum(String name, T[] values, T fallback) {
        for (T value : values) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return fallback;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // An age and not a time, so that a chunk coming into view doesn't replay what happened there before
        tag.putInt("ActionAge", level == null ? LONG_AGO : (int) Math.min(level.getGameTime() - lastActionTime, LONG_AGO));
        tag.putString("LastAction", lastAction.name());
        tag.putInt("WaterBeforePour", waterBeforePour);
        tag.putInt("KneadDirection", kneadDirection.get2DDataValue());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
