package com.mcmodders.bakersbounty;

import com.mcmodders.bakersbounty.loot.ModLootModifiers;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.bakersbounty.registry.ModMenus;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(BakersBounty.MODID)
public class BakersBounty {
    public static final String MODID = "bakersbounty";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BakersBounty(IEventBus modEventBus) {
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModRecipes.RECIPE_TYPES.register(modEventBus);
        ModLootModifiers.register(modEventBus);
    }
}
