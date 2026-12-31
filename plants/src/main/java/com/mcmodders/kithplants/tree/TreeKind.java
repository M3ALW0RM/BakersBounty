package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Locale;

/**
 * The trees there are. Any of them can be grafted onto any other, but not onto Minecraft's own (Benji's call). To add
 * one, add it here, its traits to {@link TreeLooks}, its items, and its parts and textures.
 */
public enum TreeKind implements StringRepresentable {
    /** From the forest. Its nuts are planted, roasted or ground into flour, and fall by themselves when they are ripe. */
    CHESTNUT(new Climate(2, 2)),
    /** From the plains. Its fruit has a pit in it to plant. */
    PLUM(new Climate(2, 1));

    public static final Codec<TreeKind> CODEC = StringRepresentable.fromEnum(TreeKind::values);

    private final Strain wild;

    TreeKind(Climate climate) {
        wild = new Strain(climate, Looks.WILD);
    }

    public Strain getWild() {
        return wild;
    }

    public boolean fallsByItself() {
        return this == CHESTNUT;
    }

    /** What is picked. */
    public Item getFruit() {
        return switch (this) {
            case CHESTNUT -> KithPlants.CHESTNUT.get();
            case PLUM -> KithPlants.PLUM.get();
        };
    }

    /** What is planted. */
    public Item getSeed() {
        return switch (this) {
            case CHESTNUT -> KithPlants.CHESTNUT.get();
            case PLUM -> KithPlants.PLUM_PIT.get();
        };
    }

    public Item getBranch() {
        return switch (this) {
            case CHESTNUT -> KithPlants.CHESTNUT_BRANCH.get();
            case PLUM -> KithPlants.PLUM_BRANCH.get();
        };
    }

    /** Minecraft's own, which the bark looks like too. */
    Item getLog() {
        return switch (this) {
            case CHESTNUT -> Items.OAK_LOG;
            case PLUM -> Items.CHERRY_LOG;
        };
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return key();
    }
}
