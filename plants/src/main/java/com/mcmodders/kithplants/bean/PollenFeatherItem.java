package com.mcmodders.kithplants.bean;

import com.mcmodders.kithplants.KithPlants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A feather with the pollen of a bean plant on it. Leaving it on a flower gives the feather back. */
public class PollenFeatherItem extends Item {

    public PollenFeatherItem(Properties properties) {
        super(properties);
    }

    static ItemStack of(Bean plant) {
        ItemStack stack = new ItemStack(KithPlants.POLLEN_FEATHER.get());
        stack.set(KithPlants.POLLEN, plant);
        return stack;
    }

    public static Bean getPollen(ItemStack stack) {
        Bean pollen = stack.get(KithPlants.POLLEN);
        return pollen == null ? Bean.pure(BeanLooks.WILD) : pollen;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        Bean plant = getPollen(stack);
        lines.add(plant.name().isEmpty() ? BeanLooks.name(plant.strain().looks(), false) : Component.literal(plant.name()));
        lines.add(BeanLooks.describeLooks(plant.strain().looks()));
        lines.add(BeanLooks.describeGrowth(plant.strain()));
    }
}
