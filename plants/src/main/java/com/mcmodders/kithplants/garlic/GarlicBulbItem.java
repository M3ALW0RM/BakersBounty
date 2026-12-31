package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** What is pulled up. It comes apart into cloves, each of which can be cooked or planted. */
public class GarlicBulbItem extends Item {

    public GarlicBulbItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Strain strain, int cloves) {
        ItemStack bulb = new ItemStack(KithPlants.GARLIC_BULB.get());
        bulb.set(Foodways.STRAIN, strain);
        bulb.set(KithPlants.CLOVES, cloves);
        return bulb;
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack) : Component.literal(name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("garlic.kithplants.cloves", stack.getOrDefault(KithPlants.CLOVES, 1)).withStyle(ChatFormatting.GRAY));
        lines.add(GarlicLooks.describe(stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks()));
    }
}
