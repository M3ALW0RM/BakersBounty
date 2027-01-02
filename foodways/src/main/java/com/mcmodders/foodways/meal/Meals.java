package com.mcmodders.foodways.meal;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.feast.DiningRooms;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.stew.Stewing;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Meals around Minecraft's own candles and campfires, their hosts. Near an unlit candle or any campfire food can be
 * set out. Lighting the candle starts the meal, and so does an empty hand on the campfire, which is usually lit
 * already. It lasts until the food is gone or nobody has eaten for a while. Then the candle goes out, but the campfire
 * burns on, since bread may be baking on it. A campfire with a cauldron on it is a host like any other, once its stew needs no
 * more stirring.
 * <p>
 * A feast is a meal too: at all the tables of a dining room, with the triangle as its host. The feast starts and ends it.
 */
@EventBusSubscriber(modid = Foodways.MODID)
public final class Meals {

    /** How far from the host food can be, in blocks each way. It has to be at the host's height. */
    public static final int REACH = 2;
    /** How long the meal goes on after the last bite. */
    private static final int IDLE_TICKS = 30 * 20;
    /** Shorter at a feast, where the guests have left by then. */
    private static final int FEAST_IDLE_TICKS = 15 * 20;

    /** The meals going on. A server that stops ends them, and the food stays where it is. */
    private static final Map<Level, Map<BlockPos, Meal>> ACTIVE = new WeakHashMap<>();

    private static class Meal {
        final Map<UUID, Eater> eaters = new HashMap<>();
        /** Every food somebody has tasted. */
        final List<ItemStack> eaten = new ArrayList<>();
        /** Those at a feast who aren't players. */
        final Set<UUID> guests = new HashSet<>();
        /** Where the food of a feast is, or null for any other meal. */
        @Nullable
        Set<BlockPos> places;
        int idle;

        boolean isAt(BlockPos host, BlockPos pos) {
            return places == null ? isInReach(host, pos) : places.contains(pos);
        }

        MealReading read(Eater eater) {
            return MealReading.of(eaten, eaters.size() + guests.size()).withSnack(!eater.wasHungry);
        }
    }

    private static class Eater {
        /** What this player has tasted. Foods that count as the same are in here once. */
        final Set<Object> tasted = new HashSet<>();
        /** Whether any bite was taken while not full. */
        boolean wasHungry;
    }

    private Meals() {
    }

    // --- Setting the table -----------------------------------------------------------------------------------------

    /** Whether a meal could be started here, if there were food around it. */
    public static boolean isHost(BlockState state) {
        return state.getBlock() instanceof CandleBlock && CandleBlock.canLight(state)
                || isCampfire(state) && (state.getValue(CampfireBlock.LIT) || CampfireBlock.canLight(state));
    }

    public static boolean isCampfire(BlockState state) {
        return state.getBlock() instanceof CampfireBlock;
    }

    /** The closest candle or campfire in reach that could host a meal, or null. */
    @Nullable
    public static BlockPos findHost(Level level, BlockPos pos) {
        BlockPos nearest = null;
        for (BlockPos near : around(pos)) {
            if (isHost(level.getBlockState(near)) && (nearest == null || near.distSqr(pos) < nearest.distSqr(pos))) {
                nearest = near.immutable();
            }
        }
        return nearest;
    }

    public static List<SettingBlockEntity> findSettings(Level level, BlockPos host) {
        return findSettings(level, around(host));
    }

    public static List<SettingBlockEntity> findSettings(Level level, Iterable<BlockPos> places) {
        List<SettingBlockEntity> settings = new ArrayList<>();
        for (BlockPos near : places) {
            if (level.isLoaded(near) && level.getBlockEntity(near) instanceof SettingBlockEntity setting && !setting.isEmpty()) {
                settings.add(setting);
            }
        }
        return settings;
    }

    /** Whether food around this host is being eaten. A campfire doesn't show it, unlike a candle. */
    public static boolean isInMeal(Level level, BlockPos host) {
        return findSettings(level, host).stream().anyMatch(SettingBlockEntity::isInMeal);
    }

    private static Iterable<BlockPos> around(BlockPos pos) {
        return BlockPos.betweenClosed(pos.offset(-REACH, 0, -REACH), pos.offset(REACH, 0, REACH));
    }

    /** Where this food would be set down, or null if it wouldn't be. Both sides ask. */
    @Nullable
    public static BlockPos getPlaceFor(Player player, ItemStack stack, BlockHitResult hit) {
        if (!stack.has(DataComponents.FOOD) || player.isSecondaryUseActive()) {
            return null;
        }
        Level level = player.level();
        BlockPos clicked = hit.getBlockPos();
        BlockPos pos = level.getBlockState(clicked).is(Foodways.SETTING) ? clicked : clicked.above();
        if (pos != clicked && !isOnTop(hit) || !player.mayUseItemAt(pos, Direction.UP, stack)) {
            return null;
        }
        if (level.getBlockEntity(pos) instanceof SettingBlockEntity setting) {
            // On food that is being eaten, a click is a bite
            boolean eating = pos == clicked && setting.canBite(setting.getFoodNear(hit.getLocation()));
            return eating || setting.isFull() ? null : pos;
        }
        BlockState state = level.getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty()
                && Foodways.SETTING.get().defaultBlockState().canSurvive(level, pos)
                && (findHost(level, pos) != null || DiningRooms.isOnTable(level, pos)) ? pos : null;
    }

    /** Whether the top of the block was clicked, and not a surface inside it, such as the floor of an oven. */
    private static boolean isOnTop(BlockHitResult hit) {
        return hit.getDirection() == Direction.UP && hit.getLocation().y > hit.getBlockPos().getY() + 0.99;
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }
        Level level = event.getLevel();
        BlockPos place = getPlaceFor(player, event.getItemStack(), event.getHitVec());
        if (place != null) {
            if (!level.isClientSide) {
                if (!level.getBlockState(place).is(Foodways.SETTING)) {
                    level.setBlockAndUpdate(place, Foodways.SETTING.get().defaultBlockState());
                }
                if (level.getBlockEntity(place) instanceof SettingBlockEntity setting) {
                    setting.place(player, event.getItemStack(), event.getHitVec().getLocation());
                    // Bread fresh off the campfire can join the meal
                    if (findMeal(level, place).isPresent()) {
                        setting.setInMeal(true);
                    }
                }
            }
            accept(event);
        } else if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty() && player.mayBuild()
                && isHost(level.getBlockState(event.getPos())) && !findSettings(level, event.getPos()).isEmpty()
                && !isInMeal(level, event.getPos()) && !Stewing.needsStirring(level, event.getPos())) {
            if (level instanceof ServerLevel server) {
                startByHand(server, event.getPos());
            }
            accept(event);
        }
    }

    private static void accept(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    private static void startByHand(ServerLevel level, BlockPos host) {
        BlockState state = level.getBlockState(host);
        if (!isLit(level, host)) {
            level.playSound(null, host, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
            level.setBlock(host, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
        }
        if (isCampfire(state)) {
            start(level, host);
            // It may have been burning before, so the flare is what shows that the meal has begun
            level.playSound(null, host, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 2, 1);
            level.sendParticles(ParticleTypes.LAVA, host.getX() + 0.5, host.getY() + 0.5, host.getZ() + 0.5, 8, 0.1, 0, 0.1, 0);
        }
    }

    // --- The meal --------------------------------------------------------------------------------------------------

    /** Starts a candle meal however the candle was lit: by hand, with a tool or with a burning arrow. */
    @SubscribeEvent
    public static void onBlockChanged(BlockEvent.NeighborNotifyEvent event) {
        if (event.getState().getBlock() instanceof CandleBlock && event.getState().getValue(CandleBlock.LIT)
                && event.getLevel() instanceof ServerLevel level) {
            start(level, event.getPos().immutable());
        }
    }

    private static void start(ServerLevel level, BlockPos host) {
        Map<BlockPos, Meal> meals = ACTIVE.computeIfAbsent(level, key -> new HashMap<>());
        List<SettingBlockEntity> settings = findSettings(level, host);
        // A second candle on the same table is only light
        if (settings.isEmpty() || meals.containsKey(host) || isInMeal(level, host)) {
            return;
        }
        meals.put(host, new Meal());
        settings.forEach(setting -> setting.setInMeal(true));
    }

    private static Optional<Meal> findMeal(Level level, BlockPos pos) {
        return ACTIVE.getOrDefault(level, Map.of()).entrySet().stream()
                .filter(entry -> entry.getValue().isAt(entry.getKey(), pos))
                .min((a, b) -> Double.compare(a.getKey().distSqr(pos), b.getKey().distSqr(pos)))
                .map(Map.Entry::getValue);
    }

    /** Whether a full player can still taste this: once for each different food. Only the server knows. */
    static boolean canTaste(Level level, BlockPos pos, Player player, ItemStack food) {
        return findMeal(level, pos).filter(meal -> {
            Eater eater = meal.eaters.get(player.getUUID());
            return eater == null || !eater.tasted.contains(MealReading.getSameness(food));
        }).isPresent();
    }

    /** @param hungry whether the player wasn't full before this bite */
    static void onBite(Level level, BlockPos pos, Player player, ItemStack food, boolean hungry) {
        findMeal(level, pos).ifPresent(meal -> {
            meal.idle = 0;
            Eater eater = meal.eaters.computeIfAbsent(player.getUUID(), id -> new Eater());
            eater.wasHungry |= hungry;
            if (eater.tasted.add(MealReading.getSameness(food))) {
                meal.eaten.add(food.copyWithCount(1));
                tell(level, meal, false);
            }
        });
    }

    /** Guests don't get anything from a meal, but they are company, and what they tasted was on the table. */
    static void onGuestBite(Level level, BlockPos pos, LivingEntity guest, ItemStack food) {
        findMeal(level, pos).ifPresent(meal -> {
            meal.idle = 0;
            meal.guests.add(guest.getUUID());
            if (meal.eaten.stream().noneMatch(eaten -> MealReading.getSameness(eaten).equals(MealReading.getSameness(food)))) {
                meal.eaten.add(food.copyWithCount(1));
            }
        });
    }

    /** Lets everybody eat at these places until {@link #endFeast}. Does nothing if that is so already. */
    public static void keepFeast(ServerLevel level, BlockPos host, Collection<BlockPos> places) {
        Map<BlockPos, Meal> meals = ACTIVE.computeIfAbsent(level, key -> new HashMap<>());
        if (meals.containsKey(host)) {
            return;
        }
        Meal feast = new Meal();
        feast.places = Set.copyOf(places);
        // A meal that is going on at one of the tables ends first
        for (BlockPos other : List.copyOf(meals.keySet())) {
            if (places.stream().anyMatch(place -> meals.get(other).isAt(other, place))) {
                end(level, other, meals.remove(other));
            }
        }
        meals.put(host, feast);
        findSettings(level, places).forEach(setting -> setting.setInMeal(true));
    }

    /** Whether nobody eats any more, or there is nothing left. */
    public static boolean isFeastIdle(Level level, BlockPos host) {
        Meal feast = ACTIVE.getOrDefault(level, Map.of()).get(host);
        return feast == null || feast.idle > FEAST_IDLE_TICKS || findSettings(level, feast.places).isEmpty();
    }

    public static void endFeast(Level level, BlockPos host) {
        Meal feast = ACTIVE.getOrDefault(level, Map.of()).get(host);
        if (feast != null) {
            ACTIVE.get(level).remove(host);
            end(level, host, feast);
        }
    }

    private static boolean isInReach(BlockPos host, BlockPos pos) {
        return host.getY() == pos.getY()
                && Math.max(Math.abs(host.getX() - pos.getX()), Math.abs(host.getZ() - pos.getZ())) <= REACH;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        Map<BlockPos, Meal> meals = ACTIVE.get(event.getLevel());
        if (meals == null || meals.isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        List<BlockPos> over = new ArrayList<>();
        meals.forEach((host, meal) -> {
            if (meal.places != null) {
                meal.idle++;
                // Taken down, or too far away from everybody
                if (!level.isLoaded(host) || !level.getBlockState(host).is(Feasts.TRIANGLE)) {
                    over.add(host);
                }
            } else if (++meal.idle > IDLE_TICKS || !level.isLoaded(host) || !isLit(level, host) || findSettings(level, host).isEmpty()) {
                over.add(host);
            }
        });
        for (BlockPos host : over) {
            end(level, host, meals.remove(host));
        }
    }

    private static boolean isLit(Level level, BlockPos host) {
        BlockState state = level.getBlockState(host);
        return (state.getBlock() instanceof CandleBlock || isCampfire(state)) && state.getValue(BlockStateProperties.LIT);
    }

    private static void end(Level level, BlockPos host, Meal meal) {
        (meal.places == null ? findSettings(level, host) : findSettings(level, meal.places)).forEach(setting -> setting.setInMeal(false));
        if (meal.places == null && level.isLoaded(host) && isLit(level, host) && !isCampfire(level.getBlockState(host))) {
            level.setBlock(host, level.getBlockState(host).setValue(CandleBlock.LIT, false), Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, host, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
            ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, host.getX() + 0.5, host.getY() + 0.6, host.getZ() + 0.5, 5, 0.02, 0.05, 0.02, 0.01);
        }

        meal.eaters.forEach((id, eater) -> {
            Player player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                MealEffects.give(player, meal.read(eater));
            }
        });
        tell(level, meal, true);
    }

    /** Tells each eater what the meal does for them, and at the end also how. */
    private static void tell(Level level, Meal meal, boolean over) {
        meal.eaters.forEach((id, eater) -> {
            Player player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                MealReading reading = meal.read(eater);
                MutableComponent message = describe(reading);
                player.displayClientMessage(over ? message.append(" | ").append(reading.kind().getDescription()) : message, true);
            }
        });
    }

    /** The kind and time, such as "Hot Supper 6:00". */
    public static MutableComponent describe(MealReading reading) {
        return Component.empty().append(reading.kind().getName())
                .append(String.format(Locale.ROOT, " %d:%02d", reading.seconds() / 60, reading.seconds() % 60))
                .withColor(reading.kind().getColor());
    }

    /** What the meal would be with this on the table: its kind, its time and how many different foods there are. */
    public static List<Component> preview(MealReading reading) {
        return List.of(describe(reading),
                Component.translatable("overlay.foodways.meal.foods", Math.min(reading.foods(), MealReading.MAX_FOODS), MealReading.MAX_FOODS)
                        .withStyle(ChatFormatting.GRAY));
    }
}
