package com.mcmodders.bakersbounty.registry;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.Flour;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.items.EinkornSeedItem;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.GroundStoneItem;
import com.mcmodders.bakersbounty.items.SheafItem;
import com.mcmodders.bakersbounty.items.SickleItem;
import com.mcmodders.bakersbounty.items.WaterBowlItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BakersBounty.MODID);

    public static final DeferredItem<Item> EINKORN_SEEDS = ITEMS.register("einkorn_seeds",
            () -> new EinkornSeedItem(ModBlocks.EINKORN_CROP.get(), new Item.Properties()));


    public static final DeferredItem<Item> COARSE_WHEAT_FLOUR = ITEMS.register("coarse_wheat_flour",
            () -> new FlourItem(Flour.COARSE, new Item.Properties()));
    public static final DeferredItem<Item> GRITTY_WHEAT_FLOUR = ITEMS.register("gritty_wheat_flour",
            () -> new FlourItem(Flour.GRITTY, new Item.Properties()));

    public static final DeferredItem<Item> QUERN = ITEMS.register("quern",
            () -> new BlockItem(ModBlocks.QUERN.get(), new Item.Properties()));


    public static final DeferredItem<Item> WATER_BOWL = ITEMS.register("water_bowl",
            () -> new WaterBowlItem(new Item.Properties()));

    // 3 flour make a dough ball, and four balls make a big one. Dough is shaped by hand before it bakes:
    // flatbread in either size, or a twist on a stick. A big flatbread feeds about as much as four small ones.
    // Big ones stack to 16, so a slot holds the same bread either way.
    public static final DeferredItem<Item> GRITTY_DOUGH_BALL = ITEMS.register("gritty_dough_ball",
            () -> new DoughItem(Flour.GRITTY, DoughShape.BALL, false, new Item.Properties()));
    public static final DeferredItem<Item> BIG_GRITTY_DOUGH_BALL = ITEMS.register("big_gritty_dough_ball",
            () -> new DoughItem(Flour.GRITTY, DoughShape.BALL, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> SMALL_GRITTY_FLAT_DOUGH = ITEMS.register("small_gritty_flat_dough",
            () -> new DoughItem(Flour.GRITTY, DoughShape.FLATBREAD, false, new Item.Properties()));
    public static final DeferredItem<Item> GRITTY_FLAT_DOUGH = ITEMS.register("gritty_flat_dough",
            () -> new DoughItem(Flour.GRITTY, DoughShape.FLATBREAD, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> GRITTY_TWIST_DOUGH = ITEMS.register("gritty_twist_dough",
            () -> new DoughItem(Flour.GRITTY, DoughShape.TWIST, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_GRITTY_FLATBREAD = ITEMS.registerItem(
            "small_gritty_flat_bread", BreadItem::new,
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> GRITTY_FLATBREAD = ITEMS.registerItem(
            "gritty_flat_bread", BreadItem::new,
            new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(20).saturationModifier(0.4F).build()));
    // Feeds a little less than a small flatbread, but is eaten twice as fast. The stick comes back
    public static final DeferredItem<Item> GRITTY_TWIST = ITEMS.registerItem(
            "gritty_twist", BreadItem::new,
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F)
                    .fast().usingConvertsTo(Items.STICK).build()));

    public static final DeferredItem<Item> COARSE_DOUGH_BALL = ITEMS.register("coarse_dough_ball",
            () -> new DoughItem(Flour.COARSE, DoughShape.BALL, false, new Item.Properties()));
    public static final DeferredItem<Item> BIG_COARSE_DOUGH_BALL = ITEMS.register("big_coarse_dough_ball",
            () -> new DoughItem(Flour.COARSE, DoughShape.BALL, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> SMALL_COARSE_FLAT_DOUGH = ITEMS.register("small_coarse_flat_dough",
            () -> new DoughItem(Flour.COARSE, DoughShape.FLATBREAD, false, new Item.Properties()));
    public static final DeferredItem<Item> COARSE_FLAT_DOUGH = ITEMS.register("coarse_flat_dough",
            () -> new DoughItem(Flour.COARSE, DoughShape.FLATBREAD, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> COARSE_TWIST_DOUGH = ITEMS.register("coarse_twist_dough",
            () -> new DoughItem(Flour.COARSE, DoughShape.TWIST, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_COARSE_FLATBREAD = ITEMS.registerItem(
            "small_coarse_flat_bread", BreadItem::new,
            new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> COARSE_FLATBREAD = ITEMS.registerItem(
            "coarse_flat_bread", BreadItem::new,
            new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(20).saturationModifier(0.48F).build()));
    public static final DeferredItem<Item> COARSE_TWIST = ITEMS.registerItem(
            "coarse_twist", BreadItem::new,
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.5F)
                    .fast().usingConvertsTo(Items.STICK).build()));

    public static final DeferredItem<Item> GRITTY_FLOUR_SAC = ITEMS.registerSimpleItem(
            "gritty_flour_sac",
            new Item.Properties());

    public static final DeferredItem<Item> COARSE_FLOUR_SAC = ITEMS.registerSimpleItem(
            "coarse_flour_sac",
            new Item.Properties());

    public static final DeferredItem<Item> GROUND_STONE = ITEMS.register("ground_stone",
            () -> new GroundStoneItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> WHEAT_SHEAF = ITEMS.register("wheat_sheaf",
            () -> new SheafItem(ModBlocks.WHEAT_STOOK, new Item.Properties()));
    public static final DeferredItem<Item> EINKORN_SHEAF = ITEMS.register("einkorn_sheaf",
            () -> new SheafItem(ModBlocks.EINKORN_STOOK, new Item.Properties()));
    public static final DeferredItem<Item> DRIED_WHEAT_SHEAF = ITEMS.registerSimpleItem("dried_wheat_sheaf");
    public static final DeferredItem<Item> DRIED_EINKORN_SHEAF = ITEMS.registerSimpleItem("dried_einkorn_sheaf");

    public static final DeferredItem<Item> SICKLE = ITEMS.register("sickle",
            () -> new SickleItem(new Item.Properties().durability(64)));

    public static final DeferredItem<Item> WHEAT_STOOK = ITEMS.register("wheat_stook",
            () -> new BlockItem(ModBlocks.WHEAT_STOOK.get(), new Item.Properties()));

    public static final DeferredItem<Item> EINKORN_STOOK = ITEMS.register("einkorn_stook",
            () -> new BlockItem(ModBlocks.EINKORN_STOOK.get(), new Item.Properties()));

    public static final DeferredItem<Item> DRIED_WHEAT_STOOK = ITEMS.register("dried_wheat_stook",
            () -> new BlockItem(ModBlocks.DRIED_WHEAT_STOOK.get(), new Item.Properties()));
    public static final DeferredItem<Item> DRIED_EINKORN_STOOK = ITEMS.register("dried_einkorn_stook",
            () -> new BlockItem(ModBlocks.DRIED_EINKORN_STOOK.get(), new Item.Properties()));


    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BakersBounty.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BAKERS_BOUNTY_TAB = CREATIVE_MODE_TABS.register("bakersbounty_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.bakersbounty"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModItems.EINKORN_SEEDS.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.EINKORN_SEEDS.get());
                output.accept(ModItems.QUERN.get());
                output.accept(ModItems.GROUND_STONE.get());
                output.accept(ModItems.GRITTY_WHEAT_FLOUR.get());
                output.accept(ModItems.COARSE_WHEAT_FLOUR.get());
                output.accept(ModItems.GRITTY_FLOUR_SAC.get());
                output.accept(ModItems.COARSE_FLOUR_SAC.get());
                output.accept(ModItems.WATER_BOWL.get());
                output.accept(ModItems.GRITTY_DOUGH_BALL.get());
                output.accept(ModItems.COARSE_DOUGH_BALL.get());
                output.accept(ModItems.BIG_GRITTY_DOUGH_BALL.get());
                output.accept(ModItems.BIG_COARSE_DOUGH_BALL.get());
                output.accept(ModItems.SMALL_GRITTY_FLAT_DOUGH.get());
                output.accept(ModItems.SMALL_COARSE_FLAT_DOUGH.get());
                output.accept(ModItems.GRITTY_FLAT_DOUGH.get());
                output.accept(ModItems.COARSE_FLAT_DOUGH.get());
                output.accept(ModItems.GRITTY_TWIST_DOUGH.get());
                output.accept(ModItems.COARSE_TWIST_DOUGH.get());
                output.accept(ModItems.SMALL_GRITTY_FLATBREAD.get());
                output.accept(ModItems.SMALL_COARSE_FLATBREAD.get());
                output.accept(ModItems.GRITTY_FLATBREAD.get());
                output.accept(ModItems.COARSE_FLATBREAD.get());
                output.accept(ModItems.GRITTY_TWIST.get());
                output.accept(ModItems.COARSE_TWIST.get());
                output.accept(ModItems.SICKLE.get());
                output.accept(ModItems.WHEAT_SHEAF.get());
                output.accept(ModItems.EINKORN_SHEAF.get());
                output.accept(ModItems.DRIED_WHEAT_SHEAF.get());
                output.accept(ModItems.DRIED_EINKORN_SHEAF.get());
                output.accept(ModItems.WHEAT_STOOK.get());
                output.accept(ModItems.EINKORN_STOOK.get());
                output.accept(ModItems.DRIED_WHEAT_STOOK.get());
                output.accept(ModItems.DRIED_EINKORN_STOOK.get());
            }).build());

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
        CREATIVE_MODE_TABS.register(eventBus);
    }
}