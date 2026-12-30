package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A chili, which goes by the name of its variety if it has one. */
public class ChiliItem extends Item {

    public ChiliItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack) : Component.literal(name);
    }
}
