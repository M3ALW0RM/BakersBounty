package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Seeds of one strain. Renaming them, or the chili, names the variety: see {@link ChiliBlockEntity}. */
public class ChiliSeedItem extends ItemNameBlockItem {

    public ChiliSeedItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.kithplants.named_seeds", name);
    }
}
