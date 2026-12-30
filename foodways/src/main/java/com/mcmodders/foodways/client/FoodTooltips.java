package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/** Shows the flavors of any ingredient and any dish, and the climate that seeds suit. */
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
            lines.add(DishText.describe(dish));
        }
        Strain strain = event.getItemStack().get(Foodways.STRAIN);
        if (strain != null) {
            lines.add(Component.translatable("climate.foodways.suits", strain.suits().describe()).withStyle(ChatFormatting.GRAY));
            Player player = event.getEntity();
            if (player != null) {
                Climate here = Climate.of(player.level().getBiome(player.blockPosition()).value());
                lines.add(Component.translatable("climate.foodways.here", here.describe()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        // Right under the name, ahead of the item's own lines and the debug ones
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
    }
}
