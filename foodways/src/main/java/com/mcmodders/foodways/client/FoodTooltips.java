package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/** Shows the flavors of any ingredient, and what any dish does. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class FoodTooltips {

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        List<Component> lines = new ArrayList<>();
        FoodIngredient ingredient = FoodIngredient.get(event.getItemStack().getItem());
        if (ingredient != null) {
            lines.add(DishText.describe(ingredient));
        }
        Dish dish = event.getItemStack().get(Foodways.DISH);
        if (dish != null) {
            lines.addAll(DishText.describe(dish));
        }
        // Right under the name, ahead of the item's own lines and the debug ones
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
    }
}
