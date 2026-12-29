package com.mcmodders.foodways.meal;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.playtest.PlaytestLog;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Meals around Minecraft's own candles. Near an unlit candle food can be set out, and lighting the candle starts the
 * meal. It lasts until the food is gone or nobody has eaten for a while, and then the candle goes out.
 */
@EventBusSubscriber(modid = Foodways.MODID)
public final class Meals {

    /** How far from the candle food can be, in blocks each way. It has to be at the candle's height. */
    public static final int REACH = 2;
    /** How long the candle burns after the last bite. */
    private static final int IDLE_TICKS = 30 * 20;

    /** The meals going on. A server that stops ends them, and the food stays where it is. */
    private static final Map<Level, Map<BlockPos, Meal>> ACTIVE = new WeakHashMap<>();

    private static class Meal {
        final Set<UUID> eaters = new HashSet<>();
        final List<ItemStack> eaten = new ArrayList<>();
        int idle;
    }

    private Meals() {
    }

    // --- Setting the table -----------------------------------------------------------------------------------------

    public static boolean isUnlitCandle(BlockState state) {
        return state.getBlock() instanceof CandleBlock && CandleBlock.canLight(state);
    }

    /** The closest candle in reach that isn't lit, or null. */
    @Nullable
    public static BlockPos findUnlitCandle(Level level, BlockPos pos) {
        BlockPos nearest = null;
        for (BlockPos near : around(pos)) {
            if (isUnlitCandle(level.getBlockState(near)) && (nearest == null || near.distSqr(pos) < nearest.distSqr(pos))) {
                nearest = near.immutable();
            }
        }
        return nearest;
    }

    public static List<SettingBlockEntity> findSettings(Level level, BlockPos candle) {
        List<SettingBlockEntity> settings = new ArrayList<>();
        for (BlockPos near : around(candle)) {
            if (level.isLoaded(near) && level.getBlockEntity(near) instanceof SettingBlockEntity setting && !setting.isEmpty()) {
                settings.add(setting);
            }
        }
        return settings;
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
                && findUnlitCandle(level, pos) != null ? pos : null;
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
                }
            }
            accept(event);
        } else if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty() && player.mayBuild()
                && isUnlitCandle(level.getBlockState(event.getPos())) && !findSettings(level, event.getPos()).isEmpty()) {
            if (!level.isClientSide) {
                level.playSound(null, event.getPos(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
                level.setBlock(event.getPos(), level.getBlockState(event.getPos()).setValue(CandleBlock.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            }
            accept(event);
        }
    }

    private static void accept(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    // --- The meal --------------------------------------------------------------------------------------------------

    /** Starts the meal however the candle was lit: by hand, with a tool or with a burning arrow. */
    @SubscribeEvent
    public static void onBlockChanged(BlockEvent.NeighborNotifyEvent event) {
        if (event.getState().getBlock() instanceof CandleBlock && event.getState().getValue(CandleBlock.LIT)
                && event.getLevel() instanceof ServerLevel level) {
            start(level, event.getPos().immutable());
        }
    }

    private static void start(ServerLevel level, BlockPos candle) {
        Map<BlockPos, Meal> meals = ACTIVE.computeIfAbsent(level, key -> new HashMap<>());
        List<SettingBlockEntity> settings = findSettings(level, candle);
        // A second candle on the same table is only light
        if (settings.isEmpty() || meals.containsKey(candle) || settings.stream().anyMatch(SettingBlockEntity::isInMeal)) {
            return;
        }
        meals.put(candle, new Meal());
        settings.forEach(setting -> setting.setInMeal(true));
        PlaytestLog.record(level, null, candle, "meal_start", "", settings.stream().mapToInt(setting -> setting.getFoods().size()).sum() + " foods");
    }

    /** @param finished the food, if this was its last bite */
    static void onBite(Level level, BlockPos pos, Player player, ItemStack finished) {
        ACTIVE.getOrDefault(level, Map.of()).entrySet().stream()
                .filter(entry -> isInReach(entry.getKey(), pos))
                .min((a, b) -> Double.compare(a.getKey().distSqr(pos), b.getKey().distSqr(pos)))
                .map(Map.Entry::getValue)
                .ifPresent(meal -> {
                    meal.idle = 0;
                    meal.eaters.add(player.getUUID());
                    if (!finished.isEmpty()) {
                        meal.eaten.add(finished.copyWithCount(1));
                        tell(level, meal, describe(MealReading.of(meal.eaten, meal.eaters.size())));
                    }
                });
    }

    private static boolean isInReach(BlockPos candle, BlockPos pos) {
        return candle.getY() == pos.getY()
                && Math.max(Math.abs(candle.getX() - pos.getX()), Math.abs(candle.getZ() - pos.getZ())) <= REACH;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        Map<BlockPos, Meal> meals = ACTIVE.get(event.getLevel());
        if (meals == null || meals.isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        List<BlockPos> over = new ArrayList<>();
        meals.forEach((candle, meal) -> {
            if (++meal.idle > IDLE_TICKS || !level.isLoaded(candle) || !isLit(level, candle) || findSettings(level, candle).isEmpty()) {
                over.add(candle);
            }
        });
        for (BlockPos candle : over) {
            end(level, candle, meals.remove(candle));
        }
    }

    private static boolean isLit(Level level, BlockPos candle) {
        BlockState state = level.getBlockState(candle);
        return state.getBlock() instanceof CandleBlock && state.getValue(CandleBlock.LIT);
    }

    private static void end(Level level, BlockPos candle, Meal meal) {
        findSettings(level, candle).forEach(setting -> setting.setInMeal(false));
        if (level.isLoaded(candle) && isLit(level, candle)) {
            level.setBlock(candle, level.getBlockState(candle).setValue(CandleBlock.LIT, false), Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, candle, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
            ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, candle.getX() + 0.5, candle.getY() + 0.6, candle.getZ() + 0.5, 5, 0.02, 0.05, 0.02, 0.01);
        }

        MealReading reading = MealReading.of(meal.eaten, meal.eaters.size());
        PlaytestLog.record(level, null, candle, "meal_end", reading.kind(), reading.minutes() + " minutes | " + reading.foods() + " different foods | " + reading.eaters() + " eaters");
        if (reading.minutes() > 0) {
            for (UUID id : meal.eaters) {
                Player eater = level.getServer().getPlayerList().getPlayer(id);
                if (eater != null) {
                    MealEffects.give(eater, reading);
                }
            }
            tell(level, meal, describe(reading).append(" | ").append(reading.kind().getDescription()));
        }
    }

    private static void tell(Level level, Meal meal, Component message) {
        for (UUID id : meal.eaters) {
            Player eater = level.getServer().getPlayerList().getPlayer(id);
            if (eater != null) {
                eater.displayClientMessage(message, true);
            }
        }
    }

    /** The kind and time, such as "Hot Supper 6:00". */
    public static MutableComponent describe(MealReading reading) {
        return Component.empty().append(reading.kind().getName()).append(" " + reading.minutes() + ":00")
                .withColor(reading.kind().getColor());
    }

    /** What the meal would do with this on the table: its kind, its effect and what makes it last. */
    public static List<Component> preview(MealReading reading) {
        return List.of(describe(reading),
                reading.kind().getDescription().copy().withStyle(ChatFormatting.GRAY),
                Component.translatable("overlay.foodways.meal.foods", Math.min(reading.foods(), MealReading.MAX_FOODS), MealReading.MAX_FOODS,
                        MealReading.MINUTES_PER_FOOD).withStyle(ChatFormatting.GRAY),
                Component.translatable("overlay.foodways.meal.company", MealReading.MINUTES_PER_COMPANION).withStyle(ChatFormatting.GRAY));
    }
}
