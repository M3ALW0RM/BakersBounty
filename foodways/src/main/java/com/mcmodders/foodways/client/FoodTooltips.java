package com.mcmodders.foodways.client;

import com.mcmodders.foodways.ChoppedItem;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Weight;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/** Shows the flavors and the weight of any ingredient, the flavors and ingredients of any dish, and the climate that seeds suit. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class FoodTooltips {

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = new ArrayList<>();
        FoodIngredient ingredient = FoodIngredient.get(stack);
        if (ingredient != null) {
            lines.add(DishText.describe(ingredient, stack.get(Foodways.IN_DISH)));
        }
        Dish dish = stack.get(Foodways.DISH);
        if (dish != null) {
            lines.add(DishText.describe(dish));
            // What bread is made of is in its name already, but in a stew flour is an ingredient like any other
            List<Component> ingredients = DishText.listIngredients(stack.is(Foodways.STEW) ? dish : dish.withoutBase());
            if (Screen.hasShiftDown()) {
                lines.addAll(ingredients);
            } else if (!ingredients.isEmpty()) {
                lines.add(Component.translatable("tooltip.foodways.ingredients").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        int weight = Weight.of(stack);
        if (weight > 0) {
            lines.add((stack.getCount() == 1 ? Component.translatable("weight.foodways.one", Weight.describe(weight))
                    : Component.translatable("weight.foodways.stack", Weight.describe(weight), Weight.describe(weight * stack.getCount())))
                    .withStyle(ChatFormatting.GRAY));
        }
        Strain strain = stack.get(Foodways.STRAIN);
        if (strain != null && !(stack.getItem() instanceof ChoppedItem) && !stack.is(Foodways.HIDES_CLIMATE)) {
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
