package com.mcmodders.bakersbounty.registry;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.items.EinkornSeedItem;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.FlourSacItem;
import com.mcmodders.bakersbounty.items.GroundStoneItem;
import com.mcmodders.bakersbounty.items.ScoringPatternItem;
import com.mcmodders.bakersbounty.items.SheafItem;
import com.mcmodders.bakersbounty.items.SickleItem;
import com.mcmodders.bakersbounty.items.StarterItem;
import com.mcmodders.bakersbounty.items.WaterBowlItem;
import com.mcmodders.foodways.Foodways;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BakersBounty.MODID);

    public static final DeferredItem<Item> EINKORN_SEEDS = ITEMS.register("einkorn_seeds",
            () -> new EinkornSeedItem(ModBlocks.EINKORN_CROP.get(), new Item.Properties()));


    // One flour for each grain. How it is ground is a component, and the plain item is what a quern makes
    public static final DeferredItem<Item> WHEAT_FLOUR = ITEMS.register("wheat_flour",
            () -> new FlourItem(Grain.WHEAT, ground()));
    public static final DeferredItem<Item> EINKORN_FLOUR = ITEMS.register("einkorn_flour",
            () -> new FlourItem(Grain.EINKORN, ground()));
    public static final DeferredItem<Item> CHESTNUT_FLOUR = ITEMS.register("chestnut_flour",
            () -> new FlourItem(Grain.CHESTNUT, ground()));
    public static final DeferredItem<Item> WHEAT_FLOUR_SAC = ITEMS.register("wheat_flour_sac",
            () -> new FlourSacItem(ground()));
    public static final DeferredItem<Item> EINKORN_FLOUR_SAC = ITEMS.register("einkorn_flour_sac",
            () -> new FlourSacItem(ground()));

    public static final DeferredItem<Item> CHESTNUT_FLOUR_SAC = ITEMS.register("chestnut_flour_sac",
            () -> new FlourSacItem(ground()));

    private static Item.Properties ground() {
        return new Item.Properties().component(ModDataComponents.GRIND, Grind.COARSE);
    }

    public static final DeferredItem<Item> QUERN = ITEMS.register("quern",
            () -> new BlockItem(ModBlocks.QUERN.get(), new Item.Properties()));


    public static final DeferredItem<Item> WATER_BOWL = ITEMS.register("water_bowl",
            () -> new WaterBowlItem(new Item.Properties()));
    public static final DeferredItem<Item> STARTER = ITEMS.register("starter",
            () -> new StarterItem(new Item.Properties()));

    // Dough is made on a block (see DoughBlockEntity), 3 flour to a ball, and shaped by hand before it bakes:
    // flatbread in either size, or a twist on a stick. A big flatbread feeds about as much as four small ones.
    // Big ones stack to 16, so a slot holds the same bread either way.
    public static final DeferredItem<Item> GRITTY_DOUGH_BALL = ITEMS.register("gritty_dough_ball",
            () -> new DoughItem(Grind.GRITTY, DoughShape.BALL, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_GRITTY_FLAT_DOUGH = ITEMS.register("small_gritty_flat_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.FLATBREAD, false, new Item.Properties()));
    public static final DeferredItem<Item> GRITTY_FLAT_DOUGH = ITEMS.register("gritty_flat_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.FLATBREAD, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> GRITTY_TWIST_DOUGH = ITEMS.register("gritty_twist_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.TWIST, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_GRITTY_FLATBREAD = ITEMS.registerItem(
            "small_gritty_flat_bread", properties -> new BreadItem(Grind.GRITTY, DoughShape.FLATBREAD, false, properties),
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> GRITTY_FLATBREAD = ITEMS.registerItem(
            "gritty_flat_bread", properties -> new BreadItem(Grind.GRITTY, DoughShape.FLATBREAD, true, properties),
            new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(20).saturationModifier(0.4F).build()));
    // Feeds a little less than a small flatbread, but is eaten twice as fast. The stick comes back
    public static final DeferredItem<Item> GRITTY_TWIST = ITEMS.registerItem(
            "gritty_twist", properties -> new BreadItem(Grind.GRITTY, DoughShape.TWIST, false, properties),
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F)
                    .fast().usingConvertsTo(Items.STICK).build()));

    public static final DeferredItem<Item> COARSE_DOUGH_BALL = ITEMS.register("coarse_dough_ball",
            () -> new DoughItem(Grind.COARSE, DoughShape.BALL, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_COARSE_FLAT_DOUGH = ITEMS.register("small_coarse_flat_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.FLATBREAD, false, new Item.Properties()));
    public static final DeferredItem<Item> COARSE_FLAT_DOUGH = ITEMS.register("coarse_flat_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.FLATBREAD, true, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> COARSE_TWIST_DOUGH = ITEMS.register("coarse_twist_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.TWIST, false, new Item.Properties()));
    public static final DeferredItem<Item> SMALL_COARSE_FLATBREAD = ITEMS.registerItem(
            "small_coarse_flat_bread", properties -> new BreadItem(Grind.COARSE, DoughShape.FLATBREAD, false, properties),
            new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> COARSE_FLATBREAD = ITEMS.registerItem(
            "coarse_flat_bread", properties -> new BreadItem(Grind.COARSE, DoughShape.FLATBREAD, true, properties),
            new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(20).saturationModifier(0.48F).build()));
    public static final DeferredItem<Item> COARSE_TWIST = ITEMS.registerItem(
            "coarse_twist", properties -> new BreadItem(Grind.COARSE, DoughShape.TWIST, false, properties),
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.5F)
                    .fast().usingConvertsTo(Items.STICK).build()));

    // A round loaf takes two balls with starter in them and only bakes in an oven. It is worth more there than as two
    // flatbreads, and is cut into slices at a meal. Stacks to 32, so a slot holds the same bread as any other shape.
    // The plain items are dough that hasn't risen yet and bread that has.
    public static final DeferredItem<Item> GRITTY_LOAF_DOUGH = ITEMS.register("gritty_loaf_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.LOAF, false, loafDough()));
    public static final DeferredItem<Item> COARSE_LOAF_DOUGH = ITEMS.register("coarse_loaf_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.LOAF, false, loafDough()));
    public static final DeferredItem<Item> GRITTY_LOAF = ITEMS.register("gritty_loaf",
            () -> new BreadItem(Grind.GRITTY, DoughShape.LOAF, false, sliced(DoughShape.LOAF, 12)));
    public static final DeferredItem<Item> COARSE_LOAF = ITEMS.register("coarse_loaf",
            () -> new BreadItem(Grind.COARSE, DoughShape.LOAF, false, sliced(DoughShape.LOAF, 14)));

    // A long loaf is the same bread in another shape, cut into more and smaller slices
    public static final DeferredItem<Item> GRITTY_LONG_LOAF_DOUGH = ITEMS.register("gritty_long_loaf_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.LONG_LOAF, false, loafDough()));
    public static final DeferredItem<Item> COARSE_LONG_LOAF_DOUGH = ITEMS.register("coarse_long_loaf_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.LONG_LOAF, false, loafDough()));
    public static final DeferredItem<Item> GRITTY_LONG_LOAF = ITEMS.register("gritty_long_loaf",
            () -> new BreadItem(Grind.GRITTY, DoughShape.LONG_LOAF, false, sliced(DoughShape.LONG_LOAF, 12)));
    public static final DeferredItem<Item> COARSE_LONG_LOAF = ITEMS.register("coarse_long_loaf",
            () -> new BreadItem(Grind.COARSE, DoughShape.LONG_LOAF, false, sliced(DoughShape.LONG_LOAF, 14)));

    // Four buns are one loaf's worth of dough, and together feed the same in hunger and saturation
    public static final DeferredItem<Item> GRITTY_BUN_DOUGH = ITEMS.register("gritty_bun_dough",
            () -> new DoughItem(Grind.GRITTY, DoughShape.BUN, false, loafDough().stacksTo(64)));
    public static final DeferredItem<Item> COARSE_BUN_DOUGH = ITEMS.register("coarse_bun_dough",
            () -> new DoughItem(Grind.COARSE, DoughShape.BUN, false, loafDough().stacksTo(64)));
    public static final DeferredItem<Item> GRITTY_BUN = ITEMS.register("gritty_bun",
            () -> new BreadItem(Grind.GRITTY, DoughShape.BUN, false, risen(3, 0.5F)));
    public static final DeferredItem<Item> COARSE_BUN = ITEMS.register("coarse_bun",
            () -> new BreadItem(Grind.COARSE, DoughShape.BUN, false, risen(4, 0.375F)));

    private static Item.Properties loafDough() {
        return new Item.Properties().stacksTo(32).component(ModDataComponents.RISEN, Rise.DENSE.getPercent());
    }

    private static Item.Properties sliced(DoughShape shape, int nutrition) {
        return risen(nutrition, 0.5F).stacksTo(32)
                .component(Foodways.SLICES, Rise.RISEN.getSlices(shape, false, Grain.WHEAT.getLift()));
    }

    private static Item.Properties risen(int nutrition, float saturation) {
        return new Item.Properties()
                .component(ModDataComponents.RISEN, Rise.RISEN.getPercent())
                .component(Foodways.VARIETY, Rise.RISEN.getVariety())
                .food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build());
    }

    /** Kept when a loaf is scored with them, so one of each is enough. */
    public static final Map<Scoring, DeferredItem<Item>> SCORING_PATTERNS = new EnumMap<>(Scoring.class);

    static {
        for (Scoring scoring : Scoring.values()) {
            SCORING_PATTERNS.put(scoring, ITEMS.register(scoring.getSerializedName() + "_scoring_pattern",
                    () -> new ScoringPatternItem(scoring, new Item.Properties().stacksTo(1))));
        }
    }

    public static final DeferredItem<Item> STONE_OVEN = ITEMS.register("stone_oven",
            () -> new BlockItem(ModBlocks.STONE_OVEN.get(), new Item.Properties()));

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
                output.accept(ModItems.STONE_OVEN.get());
                output.accept(ModItems.GROUND_STONE.get());
                for (Grain grain : Grain.values()) {
                    for (Grind grind : grain.getGrinds()) {
                        output.accept(grain.getFlour(grind, 1));
                        output.accept(grain.getSac(grind));
                    }
                }
                output.accept(ModItems.WATER_BOWL.get());
                output.accept(ModItems.STARTER.get());
                for (Grain grain : Grain.values()) {
                    Blend blend = Blend.of(List.of(grain));
                    for (DeferredItem<Item> item : List.of(
                            GRITTY_DOUGH_BALL, COARSE_DOUGH_BALL, SMALL_GRITTY_FLAT_DOUGH, SMALL_COARSE_FLAT_DOUGH,
                            GRITTY_FLAT_DOUGH, COARSE_FLAT_DOUGH, GRITTY_TWIST_DOUGH, COARSE_TWIST_DOUGH,
                            GRITTY_LOAF_DOUGH, COARSE_LOAF_DOUGH, GRITTY_LONG_LOAF_DOUGH, COARSE_LONG_LOAF_DOUGH,
                            GRITTY_BUN_DOUGH, COARSE_BUN_DOUGH, SMALL_GRITTY_FLATBREAD, SMALL_COARSE_FLATBREAD,
                            GRITTY_FLATBREAD, COARSE_FLATBREAD, GRITTY_TWIST, COARSE_TWIST,
                            GRITTY_LOAF, COARSE_LOAF, GRITTY_LONG_LOAF, COARSE_LONG_LOAF, GRITTY_BUN, COARSE_BUN)) {
                        if (grain.getGrinds().contains(getGrind(item.get()))) {
                            output.accept(DoughTraits.of(item.toStack()).with(blend).applyTo(item.toStack()));
                        }
                    }
                }
                output.accept(ModItems.SICKLE.get());
                SCORING_PATTERNS.values().forEach(output::accept);
                output.accept(ModItems.WHEAT_SHEAF.get());
                output.accept(ModItems.EINKORN_SHEAF.get());
                output.accept(ModItems.DRIED_WHEAT_SHEAF.get());
                output.accept(ModItems.DRIED_EINKORN_SHEAF.get());
                output.accept(ModItems.WHEAT_STOOK.get());
                output.accept(ModItems.EINKORN_STOOK.get());
                output.accept(ModItems.DRIED_WHEAT_STOOK.get());
                output.accept(ModItems.DRIED_EINKORN_STOOK.get());
            }).build());

    private static Grind getGrind(Item doughOrBread) {
        return doughOrBread instanceof BreadItem bread ? bread.getGrind() : ((DoughItem) doughOrBread).getGrind();
    }

    public static void register(IEventBus eventBus) {
        // Flour from before each grain had its own turns into coarse wheat flour
        for (String grind : List.of("gritty", "coarse")) {
            alias(grind + "_wheat_flour", "wheat_flour");
            alias(grind + "_flour_sac", "wheat_flour_sac");
        }
        ITEMS.register(eventBus);
        CREATIVE_MODE_TABS.register(eventBus);
    }

    private static void alias(String from, String to) {
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, from), ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, to));
    }
}
