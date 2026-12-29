package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** How finely flour is ground. Which grain it comes from is up to the item (see Grain). */
public enum Grind implements StringRepresentable {
    GRITTY,
    COARSE;

    public static final Codec<Grind> CODEC = StringRepresentable.fromEnum(Grind::values);

    /** The grind of flour or a sac of it. */
    public static Grind of(ItemStack flour) {
        return flour.getOrDefault(ModDataComponents.GRIND.get(), COARSE);
    }

    /** The name of flour or a sac of it, such as "Gritty Einkorn Flour". */
    public static Component name(ItemStack flour) {
        return Component.translatable(flour.getDescriptionId() + "." + of(flour).key());
    }

    public Component getName() {
        return Component.translatable("grind.bakersbounty." + key());
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return key();
    }
}
