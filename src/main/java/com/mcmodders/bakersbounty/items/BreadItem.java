package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Rustic;
import com.mcmodders.foodways.Foodways;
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

    private final Grind grind;
    private final DoughShape shape;
    private final boolean big;

    public BreadItem(Grind grind, DoughShape shape, boolean big, Properties properties) {
        super(properties);
        this.grind = grind;
        this.shape = shape;
        this.big = big;
    }

    public Grind getGrind() {
        return grind;
    }

    public DoughShape getShape() {
        return shape;
    }

    public boolean isBig() {
        return big;
    }

    /** How many balls of dough went into one of these. */
    public int getBalls() {
        return shape.getBalls(big);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Bake.of(stack).describe(DoughTraits.name(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            tooltip.add(describe(food).copy().withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(DoughTraits.describeFlour(grind, Blend.of(stack)).copy().withStyle(ChatFormatting.GRAY));
        Rise rise = Rise.of(stack);
        if (rise != null && !(rise == Rise.RISEN && shape == DoughShape.LOAF)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.rise." + rise.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        }
        if (Bake.of(stack) != Bake.GOLDEN) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.bake").withStyle(ChatFormatting.GRAY));
        }
        if (stack.has(Foodways.SLICES)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.slices", stack.get(Foodways.SLICES)).withStyle(ChatFormatting.GRAY));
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
