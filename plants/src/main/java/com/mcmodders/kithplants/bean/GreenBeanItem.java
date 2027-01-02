package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A pod that was picked green: a vegetable, and no seed. It keeps only what can be seen of its strain, see {@link BeanLooks#seenOnPod}. */
public class GreenBeanItem extends Item {

    public GreenBeanItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Strain strain, int count) {
        ItemStack stack = new ItemStack(KithPlants.GREEN_BEAN.get(), count);
        stack.set(Foodways.STRAIN, BeanLooks.seenOnPod(strain));
        BeanLooks.applyTo(stack, true);
        return stack;
    }

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        BeanLooks.applyTo(stack, true);
    }

    @Override
    public Component getName(ItemStack stack) {
        Looks looks = stack.getOrDefault(Foodways.STRAIN, BeanLooks.WILD).looks();
        return looks.name().isEmpty() ? BeanLooks.name(looks, true) : Component.translatable("item.kithplants.named_pods", looks.name());
    }
}
