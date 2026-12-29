package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Rustic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/** Baked bread, which can be rustic and have ingredients in it. */
public class BreadItem extends Item {

    private final int balls;

    public BreadItem(int balls, Properties properties) {
        super(properties);
        this.balls = balls;
    }

    /** How many balls of dough went into one of these. */
    public int getBalls() {
        return balls;
    }

    @Override
    public Component getName(ItemStack stack) {
        return DoughTraits.name(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            tooltip.add(describe(food).copy().withStyle(ChatFormatting.GRAY));
        }
        if (Rustic.is(stack)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.rustic").withStyle(ChatFormatting.GRAY));
        }
    }

    /** The numbers that tell breads apart, such as "7 hunger, 5 saturation, 3.2 s to eat". */
    public static Component describe(FoodProperties food) {
        return Component.translatable("tooltip.bakersbounty.bread", food.nutrition(),
                format(Math.min(food.saturation(), FoodConstants.MAX_SATURATION)), format(food.eatSeconds()));
    }

    /** At most one decimal, and none if it is zero. */
    private static String format(float number) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(number);
    }
}
