package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Grind;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Nine flour of one grain and grind, for storage. */
public class FlourSacItem extends Item {

    public FlourSacItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Grind.name(stack);
    }
}
