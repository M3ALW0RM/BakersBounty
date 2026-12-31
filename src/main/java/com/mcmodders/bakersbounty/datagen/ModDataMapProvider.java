package com.mcmodders.bakersbounty.datagen;

import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.DataMapProvider;

import java.util.concurrent.CompletableFuture;

/** Tells Foodways what our ingredients bring to a dish. */
public class ModDataMapProvider extends DataMapProvider {

    public ModDataMapProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void gather(HolderLookup.Provider registries) {
        // Dough counts flour in balls. The weight is for a stew, which takes one flour for two bowls
        for (Grain grain : Grain.values()) {
            builder(Foodways.INGREDIENT).add(grain.getFlour().builtInRegistryHolder(), grain == Grain.CHESTNUT
                    ? FoodIngredient.of(Part.BASE, Flavor.SWEET, 1, 10) : FoodIngredient.plain(Part.BASE, 10), false);
        }
        // Only tasted in bread that rose for long. Part of the base, not something added to it
        builder(Foodways.INGREDIENT).add(ModItems.STARTER, FoodIngredient.of(Part.BASE, Flavor.SOUR, 1, 0), false);
    }
}
