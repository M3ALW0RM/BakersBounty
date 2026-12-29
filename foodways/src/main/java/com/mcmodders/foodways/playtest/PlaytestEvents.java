package com.mcmodders.foodways.playtest;

import com.mcmodders.foodways.Foodways;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/** Records what can be seen from outside a food mod: growing, crafting, picking up, eating, and how the player is doing. */
@EventBusSubscriber(modid = Foodways.MODID)
public final class PlaytestEvents {

    private static final int STATUS_INTERVAL = 60 * 20;
    /** Holding use shows the same message many times a second. */
    private static final int SAME_MESSAGE_TICKS = 40;

    private static final Map<UUID, Activity> ACTIVITY = new HashMap<>();

    /** What is counted instead of getting a row each time. */
    private static class Activity {
        int broken;
        int placed;
        String message = "";
        long messageTime;
    }

    private PlaytestEvents() {
    }

    private static Activity getActivity(ServerPlayer player) {
        return ACTIVITY.computeIfAbsent(player.getUUID(), id -> new Activity());
    }

    /** Blocks that belong to making food. The rest is only counted. */
    private static boolean isFoodBlock(BlockState state) {
        return PlaytestLog.isFromMod(BuiltInRegistries.BLOCK.getKey(state.getBlock())) || state.getBlock() instanceof CropBlock
                || state.getBlock() instanceof CampfireBlock || state.getBlock() instanceof CandleBlock;
    }

    private static boolean isFromMod(ItemStack stack) {
        return PlaytestLog.isFromMod(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static void record(ServerPlayer player, String action, Object what, Object details) {
        PlaytestLog.record(player.level(), player, null, action, what, details);
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && PlaytestLog.isOn()) {
            record(player, "join", "", "");
            player.sendSystemMessage(Component.translatable("message.foodways.playtest_log",
                    "playtest/" + PlaytestLog.getFile(player.server).getFileName()));
        }
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "leave", "", "");
            ACTIVITY.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        ACTIVITY.clear();
        PlaytestLog.close();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            if (isFoodBlock(event.getState())) {
                PlaytestLog.record(player.level(), player, event.getPos(), "break", event.getState(), player.getMainHandItem());
            } else {
                getActivity(player).broken++;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isFoodBlock(event.getPlacedBlock())) {
                PlaytestLog.record(player.level(), player, event.getPos(), "place", event.getPlacedBlock(), "");
            } else {
                getActivity(player).placed++;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (event.getEntity() instanceof ServerPlayer player && state.getBlock() instanceof CampfireBlock && !event.getItemStack().isEmpty()) {
            PlaytestLog.record(player.level(), player, event.getPos(), "use_on_campfire", event.getItemStack(), state);
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "craft", event.getCrafting(), "");
        }
    }

    @SubscribeEvent
    public static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "smelt", event.getSmelting(), "");
        }
    }

    /** Everything from a mod, and the first of anything else. */
    @SubscribeEvent
    public static void onPickUp(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            ItemStack before = event.getOriginalStack();
            ItemStack taken = before.copyWithCount(before.getCount() - event.getCurrentStack().getCount());
            // The game counts it right after this
            boolean first = player.getStats().getValue(Stats.ITEM_PICKED_UP.get(before.getItem())) == 0;
            if (!taken.isEmpty() && (first || isFromMod(taken))) {
                record(player, "pick_up", taken, first ? "first" : "");
            }
        }
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().has(DataComponents.FOOD)) {
            record(player, "eat", event.getItem().copyWithCount(1), describeCondition(player));
        }
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "wake_up", "", "");
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "die", event.getSource().getMsgId(), describeCondition(player));
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            record(player, "enter", event.getTo().location(), "");
        }
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAdvancement().value().display().isPresent()) {
            record(player, "advancement", event.getAdvancement().id(), "");
        }
    }

    /** Text above the hotbar: how far a step is, or why nothing happened. */
    public static void onMessage(ServerPlayer player, Component message) {
        Activity activity = getActivity(player);
        String text = message.getString();
        long now = player.level().getGameTime();
        if (!text.equals(activity.message) || now - activity.messageTime > SAME_MESSAGE_TICKS) {
            record(player, "message", text, "");
        }
        activity.message = text;
        activity.messageTime = now;
    }

    /** Every minute: how the player is, how much they dug and built, and what food things they carry. */
    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % STATUS_INTERVAL == 0) {
            Activity activity = getActivity(player);
            record(player, "status", describeCondition(player) + " | broke " + activity.broken + " | placed " + activity.placed,
                    describeFoodThings(player.getInventory()));
            activity.broken = 0;
            activity.placed = 0;
        }
    }

    private static String describeCondition(ServerPlayer player) {
        return "health " + Math.round(player.getHealth()) + " | hunger " + player.getFoodData().getFoodLevel();
    }

    private static String describeFoodThings(Inventory inventory) {
        Map<String, Integer> counts = new TreeMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && (isFromMod(stack) || stack.has(DataComponents.FOOD))) {
                Item item = stack.getItem();
                counts.merge(BuiltInRegistries.ITEM.getKey(item).toString(), stack.getCount(), Integer::sum);
            }
        }
        return counts.entrySet().stream().map(entry -> entry.getValue() + " " + entry.getKey()).collect(Collectors.joining(" | "));
    }
}
