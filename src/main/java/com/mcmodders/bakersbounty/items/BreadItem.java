package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Rustic;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.foodways.Foodways;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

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

    /** How much dough went into one of these, in half balls. */
    public int getHalves() {
        return shape.getHalves(big);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Bake.of(stack).describe(DoughTraits.name(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(DoughTraits.describeFlour(grind, Blend.of(stack)).copy().withStyle(ChatFormatting.GRAY));
        if (stack.has(Foodways.SLICES)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.slices", stack.get(Foodways.SLICES)).withStyle(ChatFormatting.GRAY));
        }
        if (Rustic.is(stack)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.rustic").withStyle(ChatFormatting.GRAY));
        }
        Scoring scoring = Scoring.of(stack);
        if (scoring != null) {
            tooltip.add(scoring.describe().copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
