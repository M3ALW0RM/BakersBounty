package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** From a bulb that was roasted whole. It is an ingredient of its own: sweeter than a raw clove and less strong. */
public class RoastedCloveItem extends Item {

    public RoastedCloveItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Strain strain, int count) {
        ItemStack stack = new ItemStack(KithPlants.GARLIC_ROASTED_CLOVE.get(), count);
        stack.set(Foodways.STRAIN, strain);
        GarlicLooks.applyTo(stack, true);
        return stack;
    }

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        GarlicLooks.applyTo(stack, true);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.kithplants.named_roasted_clove", name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(GarlicLooks.describe(stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks(), true));
    }
}
