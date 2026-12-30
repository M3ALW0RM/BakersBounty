package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * The pattern cut into a loaf before it bakes. It is only for looks and never changes what the bread does, so that no
 * pattern is the best one. Each has a texture for round loaves and one for long ones.
 */
public enum Scoring implements StringRepresentable {
    CROSS,
    SLASHES,
    LATTICE,
    SPIRAL,
    WHEAT_EAR,
    SUN;

    public static final Codec<Scoring> CODEC = StringRepresentable.fromEnum(Scoring::values);

    /** What is cut into this dough or bread, or null. */
    @Nullable
    public static Scoring of(ItemStack stack) {
        return stack.get(ModDataComponents.SCORING.get());
    }

    /** The pattern to hold against the dough, which is kept. */
    public Item getPattern() {
        return ModItems.SCORING_PATTERNS.get(this).get();
    }

    public Component getName() {
        return Component.translatable("scoring.bakersbounty." + getSerializedName());
    }

    /** Such as "Scored: Cross". */
    public Component describe() {
        return Component.translatable("tooltip.bakersbounty.scored", getName());
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
