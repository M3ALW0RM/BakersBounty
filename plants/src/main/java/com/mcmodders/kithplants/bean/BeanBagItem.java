package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.ChoppedItem;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.IngredientSack;
import com.mcmodders.foodways.Weight;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Holds beans of many kinds in one slot, and gives them out by chance (Benji's idea). Beans that are picked up go in by themselves. */
public class BeanBagItem extends Item implements IngredientSack {

    private static final int BAR_COLOR = 0xC9A26B;
    private static final int BAR_LENGTH = 13;

    public BeanBagItem(Properties properties) {
        super(properties);
    }

    public static BagContents getContents(ItemStack bag) {
        return bag.getOrDefault(KithPlants.BAG_CONTENTS, BagContents.EMPTY);
    }

    private static void change(ItemStack bag, Bean bean, int count) {
        bag.set(KithPlants.BAG_CONTENTS, getContents(bag).with(bean, count));
    }

    /** Moves as many as fit, and returns how many. */
    public static int fill(ItemStack bag, ItemStack beans) {
        if (!beans.is(KithPlants.BEAN)) {
            return 0;
        }
        Bean bean = Bean.of(beans);
        int count = Math.min(beans.getCount(), getContents(bag).getRoomFor(bean));
        if (count > 0) {
            change(bag, bean, count);
            beans.shrink(count);
        }
        return count;
    }

    /** Up to this many of one kind. */
    public static ItemStack take(ItemStack bag, Bean bean, int most) {
        for (BagContents.Kind kind : getContents(bag).kinds()) {
            if (kind.bean().equals(bean)) {
                int count = Math.min(most, kind.count());
                change(bag, bean, -count);
                return BeanItem.of(bean, count);
            }
        }
        return ItemStack.EMPTY;
    }

    // In the inventory, as with Minecraft's bundle

    /** Used with the bag on beans, or on an empty slot to put one down. */
    @Override
    public boolean overrideStackedOnOther(ItemStack bag, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY) {
            return false;
        }
        ItemStack there = slot.getItem();
        if (there.isEmpty()) {
            Bean drawn = getContents(bag).draw(bean -> true);
            if (drawn != null && slot.mayPlace(BeanItem.of(drawn, 1))) {
                slot.safeInsert(take(bag, drawn, 1));
                play(player, false);
            }
            return true;
        }
        if (!there.is(KithPlants.BEAN)) {
            return false;
        }
        int room = getContents(bag).getRoomFor(Bean.of(there));
        ItemStack taken = slot.safeTake(there.getCount(), room, player);
        if (fill(bag, taken) > 0) {
            play(player, true);
        }
        return true;
    }

    /** Used with beans on the bag, or with nothing to draw one. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack bag, ItemStack held, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }
        if (held.isEmpty()) {
            Bean drawn = getContents(bag).draw(bean -> true);
            if (drawn != null) {
                cursor.set(take(bag, drawn, 1));
                play(player, false);
            }
            return true;
        }
        if (!held.is(KithPlants.BEAN)) {
            return false;
        }
        if (fill(bag, held) > 0) {
            play(player, true);
        }
        return true;
    }

    public static void play(Player player, boolean in) {
        player.playSound(in ? SoundEvents.BUNDLE_INSERT : SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.getRandom().nextFloat() * 0.4F);
    }

    /** What doesn't fit is picked up as always. */
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        ItemEntity entity = event.getItemEntity();
        Player player = event.getPlayer();
        if (!entity.getItem().is(KithPlants.BEAN) || entity.hasPickUpDelay() || event.canPickup() == TriState.FALSE
                || entity.getTarget() != null && !entity.getTarget().equals(player.getUUID())) {
            return;
        }
        // This very stack, because Minecraft goes on with it
        ItemStack beans = entity.getItem();
        int filled = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && !beans.isEmpty(); slot++) {
            ItemStack bag = player.getInventory().getItem(slot);
            if (bag.getItem() instanceof BeanBagItem) {
                filled += fill(bag, beans);
            }
        }
        if (filled == 0) {
            return;
        }
        player.take(entity, filled);
        if (beans.isEmpty()) {
            entity.discard();
            event.setCanPickup(TriState.FALSE);
        }
    }

    // Sowing

    private static boolean canPlant(Level level, BlockPos pos, Direction face, Bean bean) {
        return BeanItem.getProblemPlanting(level, pos, face, BeanItem.of(bean, 1)) == null;
    }

    /** Why none of the beans in it can be planted there, or null. */
    public static Component getProblemPlanting(Level level, BlockPos pos, Direction face, ItemStack bag) {
        Bean any = getContents(bag).draw(bean -> true);
        return any == null || getContents(bag).draw(bean -> canPlant(level, pos, face, bean)) != null ? null
                : BeanItem.getProblemPlanting(level, pos, face, BeanItem.of(any, 1));
    }

    /** One by chance, out of those that can grow there. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack bag = context.getItemInHand();
        BlockPos pos = context.getClickedPos();
        Bean drawn = getContents(bag).draw(bean -> canPlant(context.getLevel(), pos, context.getClickedFace(), bean));
        if (drawn == null) {
            return InteractionResult.PASS;
        }
        ItemStack bean = BeanItem.of(drawn, 1);
        InteractionResult result = bean.getItem().useOn(new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), bean,
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), pos, context.isInside())));
        if (bean.isEmpty()) {
            change(bag, drawn, -1);
        }
        return result;
    }

    // Cooking

    /** As if all of it were one ingredient, in steps of weight. A mix has the color of everything in it. */
    @Override
    public ItemStack asIngredient(ItemStack bag) {
        List<BagContents.Kind> kinds = getContents(bag).kinds();
        int grams = 0;
        long red = 0;
        long green = 0;
        long blue = 0;
        for (BagContents.Kind kind : kinds) {
            int weight = BeanLooks.weight(kind.bean().strain().looks()) * kind.count();
            int color = BeanLooks.beanColor(kind.bean().strain().looks());
            grams += weight;
            red += (long) FastColor.ARGB32.red(color) * weight;
            green += (long) FastColor.ARGB32.green(color) * weight;
            blue += (long) FastColor.ARGB32.blue(color) * weight;
        }
        if (grams == 0) {
            return ItemStack.EMPTY;
        }
        Bean first = kinds.getFirst().bean();
        Optional<String> called = BeanLooks.inDish(first.strain().looks(), false).called();
        boolean mixed = kinds.stream().anyMatch(kind -> !BeanLooks.inDish(kind.bean().strain().looks(), false).called().equals(called));
        ItemStack all = new ItemStack(KithPlants.BEAN.get());
        // It isn't one kind of bean, and would be described as a wild one
        all.remove(Foodways.STRAIN);
        all.remove(KithPlants.GENES);
        all.set(Foodways.WEIGHT, Weight.STEP);
        all.set(Foodways.IN_DISH, new InDish(0, Optional.empty(), FastColor.ARGB32.color((int) (red / grams), (int) (green / grams), (int) (blue / grams)) & 0xFFFFFF,
                mixed ? Optional.of("ingredient.kithplants.bean.mixed") : called));
        all.setCount(grams / Weight.STEP);
        return all;
    }

    @Override
    public List<ItemStack> pour(Player player, ItemStack bag, int grams) {
        List<ItemStack> poured = new ArrayList<>();
        ItemStack from = player.hasInfiniteMaterials() ? bag.copy() : bag;
        int left = grams;
        while (left > 0) {
            // Only if nothing smaller is left is one cut up
            int room = left;
            Bean drawn = getContents(from).draw(bean -> BeanLooks.weight(bean.strain().looks()) <= room);
            if (drawn == null) {
                drawn = getContents(from).draw(bean -> true);
            }
            if (drawn == null) {
                break;
            }
            ItemStack bean = take(from, drawn, 1);
            int weight = Weight.of(bean);
            if (weight > left) {
                poured.add(ChoppedItem.of(bean, left));
                if (!player.hasInfiniteMaterials()) {
                    player.getInventory().placeItemBackInInventory(ChoppedItem.of(bean, weight - left));
                }
            } else {
                poured.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, bean)).findFirst()
                        .ifPresentOrElse(stack -> stack.grow(1), () -> poured.add(bean));
            }
            left -= weight;
        }
        return poured;
    }

    // The item

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !getContents(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.min(BAR_LENGTH, 1 + Mth.floor((float) getContents(stack).getTotal() * (BAR_LENGTH - 1) / BagContents.MAX_BEANS));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return getContents(stack).isEmpty() ? Optional.empty() : Optional.of(getContents(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("item.kithplants.bean_bag.fullness", getContents(stack).getTotal(), BagContents.MAX_BEANS).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void onDestroyed(ItemEntity entity) {
        List<ItemStack> beans = getContents(entity.getItem()).kinds().stream().map(BagContents.Kind::toStack).toList();
        entity.getItem().remove(KithPlants.BAG_CONTENTS);
        ItemUtils.onContainerDestroyed(entity, beans);
    }
}
