package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A chili, which goes by the name of its variety if it has one. */
public class ChiliItem extends Item {

    /** Grams. As many of the smallest as fit in any stack. */
    private static final int MAX_STACK_WEIGHT = 640;

    public ChiliItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks().name();
        Component chili = name.isEmpty() ? super.getName(stack) : Component.literal(name);
        return isGreen(stack) ? Component.translatable("item.kithplants.green_chili", chili) : chili;
    }

    public static boolean isGreen(ItemStack stack) {
        return stack.has(KithPlants.GREEN);
    }

    public static ItemStack of(Strain strain, int count) {
        return of(strain, false, count);
    }

    /** @param green picked before it was ripe */
    public static ItemStack of(Strain strain, boolean green, int count) {
        ItemStack chilies = new ItemStack(KithPlants.CHILI.get(), count);
        chilies.set(Foodways.STRAIN, strain);
        if (green) {
            chilies.set(KithPlants.GREEN, Unit.INSTANCE);
        }
        describe(chilies);
        return chilies;
    }

    /** Runs whenever a stack is made or loaded, so chilies from before they had a weight get one and stack with new ones. */
    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        describe(stack);
    }

    /** Everything about a chili follows from its strain and whether it is green. This writes it down for recipes, which know nothing of chilies. */
    private static void describe(ItemStack stack) {
        Looks looks = stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks();
        int weight = ChiliLooks.weight(looks);
        stack.set(Foodways.WEIGHT, weight);
        stack.set(DataComponents.MAX_STACK_SIZE, MAX_STACK_WEIGHT / weight);
        stack.set(Foodways.IN_DISH, ChiliLooks.inDish(looks, isGreen(stack)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(ChiliLooks.describe(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks(), isGreen(stack)));
    }
}
