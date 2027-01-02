package com.mcmodders.kithplants;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.bean.BagContents;
import com.mcmodders.kithplants.bean.Bean;
import com.mcmodders.kithplants.bean.BeanBagItem;
import com.mcmodders.kithplants.bean.BeanBlockEntity;
import com.mcmodders.kithplants.bean.BeanItem;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mcmodders.kithplants.bean.BeanPlantBlock;
import com.mcmodders.kithplants.bean.BeanVineBlock;
import com.mcmodders.kithplants.bean.Genes;
import com.mcmodders.kithplants.bean.GreenBeanItem;
import com.mcmodders.kithplants.bean.PollenFeatherItem;
import com.mcmodders.kithplants.bean.TakeBeansPayload;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliBlockEntity;
import com.mcmodders.kithplants.chili.ChiliItem;
import com.mcmodders.kithplants.chili.ChiliLooks;
import com.mcmodders.kithplants.chili.ChiliSeedItem;
import com.mcmodders.kithplants.garlic.GarlicBlock;
import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import com.mcmodders.kithplants.garlic.GarlicBulbItem;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.garlic.GarlicPlantingItem;
import com.mcmodders.kithplants.garlic.RoastedCloveItem;
import com.mcmodders.kithplants.thyme.ThymeBlock;
import com.mcmodders.kithplants.thyme.ThymeBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeBunchBlock;
import com.mcmodders.kithplants.thyme.ThymeBunchBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeLooks;
import com.mcmodders.kithplants.thyme.ThymeSprigItem;
import com.mcmodders.kithplants.tree.LimbBlock;
import com.mcmodders.kithplants.tree.TreeBlockEntity;
import com.mcmodders.kithplants.tree.TreeItem;
import com.mcmodders.kithplants.tree.TreeKind;
import com.mcmodders.kithplants.tree.TreeLeavesBlock;
import com.mcmodders.kithplants.tree.TreeLooks;
import com.mcmodders.kithplants.tree.TrunkBlock;
import com.mcmodders.kithplants.tree.WildTreeFeature;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCookingSerializer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plant Plenitude, the plants of Kith & Kitchen. How they are bred is in Foodways, so that the grains of a food mod can use it too. */
@Mod(KithPlants.MODID)
public class KithPlants {

    public static final String MODID = "kithplants";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);

    public static final DeferredHolder<RecipeSerializer<?>, TakeApartRecipe.Serializer> TAKE_APART =
            RECIPE_SERIALIZERS.register("take_apart", TakeApartRecipe.Serializer::new);
    /** Ticks on a campfire, as for most of Minecraft's food. */
    public static final int CAMPFIRE_TIME = 600;
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCookingSerializer<RoastingRecipe>> ROASTING =
            RECIPE_SERIALIZERS.register("roasting", () -> new SimpleCookingSerializer<>(RoastingRecipe::new, CAMPFIRE_TIME));

    /** Ticks for a chestnut on a campfire. */
    public static final int CHESTNUT_TIME = 400;

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MODID);
    public static final DeferredHolder<Feature<?>, WildTreeFeature> WILD_TREE = FEATURES.register("wild_tree", WildTreeFeature::new);

    private static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** On a chili that was picked before it was ripe. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> GREEN =
            DATA_COMPONENTS.registerComponentType("green", builder -> builder
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /** On a branch that was cut before anybody could see what it bears. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> UNPROVEN =
            DATA_COMPONENTS.registerComponentType("unproven", builder -> builder
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /** How many cloves there are in a garlic bulb. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CLOVES =
            DATA_COMPONENTS.registerComponentType("cloves", builder -> builder
                    .persistent(ExtraCodecs.intRange(1, Item.DEFAULT_MAX_STACK_SIZE))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What is in a bean besides what shows, which is in {@code foodways:strain} as for every plant. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Genes>> GENES =
            DATA_COMPONENTS.registerComponentType("genes", builder -> builder.persistent(Genes.CODEC).networkSynchronized(Genes.STREAM_CODEC).cacheEncoding());
    /** On a feather, the plant it is from. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Bean>> POLLEN =
            DATA_COMPONENTS.registerComponentType("pollen", builder -> builder.persistent(Bean.CODEC).networkSynchronized(Bean.STREAM_CODEC).cacheEncoding());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BagContents>> BAG_CONTENTS =
            DATA_COMPONENTS.registerComponentType("bag_contents", builder -> builder.persistent(BagContents.CODEC).networkSynchronized(BagContents.STREAM_CODEC).cacheEncoding());

    /** Grams of a harvest that fit in one stack. As many of the smallest as fit in any stack. */
    public static final int MAX_STACK_WEIGHT = 640;

    public static final DeferredBlock<ChiliBlock> CHILI_PLANT = BLOCKS.registerBlock("chili_plant", ChiliBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChiliBlockEntity>> CHILI_PLANT_ENTITY =
            BLOCK_ENTITIES.register("chili_plant", () -> BlockEntityType.Builder.of(ChiliBlockEntity::new, CHILI_PLANT.get()).build(null));

    public static final DeferredItem<Item> CHILI = ITEMS.register("chili", () -> new ChiliItem(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.3F).build())
            .component(Foodways.STRAIN, ChiliBlock.WILD)
            .component(Foodways.WEIGHT, ChiliLooks.weight(Looks.WILD))
            .component(Foodways.IN_DISH, ChiliLooks.inDish(Looks.WILD, false))));
    public static final DeferredItem<Item> CHILI_SEEDS = ITEMS.register("chili_seeds", () -> new ChiliSeedItem(
            CHILI_PLANT.get(), new Item.Properties().component(Foodways.STRAIN, ChiliBlock.WILD)));

    public static final DeferredBlock<GarlicBlock> GARLIC_PLANT = BLOCKS.registerBlock("garlic_plant", GarlicBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GarlicBlockEntity>> GARLIC_PLANT_ENTITY =
            BLOCK_ENTITIES.register("garlic_plant", () -> BlockEntityType.Builder.of(GarlicBlockEntity::new, GARLIC_PLANT.get()).build(null));

    public static final DeferredItem<Item> GARLIC_BULB = ITEMS.register("garlic_bulb", () -> new GarlicBulbItem(false, new Item.Properties()
            .component(Foodways.STRAIN, GarlicBlock.WILD)
            .component(CLOVES, GarlicLooks.bredCloves(Looks.WILD))));
    public static final DeferredItem<Item> GARLIC_CLOVE = ITEMS.register("garlic_clove", () -> new GarlicPlantingItem(
            GARLIC_PLANT.get(), false, new Item.Properties()
            .component(Foodways.STRAIN, GarlicBlock.WILD)
            .component(Foodways.WEIGHT, GarlicLooks.weight(Looks.WILD))
            .component(Foodways.IN_DISH, GarlicLooks.inDish(Looks.WILD, false))));
    public static final DeferredItem<Item> GARLIC_ROASTED_BULB = ITEMS.register("garlic_roasted_bulb", () -> new GarlicBulbItem(true, new Item.Properties()
            .component(Foodways.STRAIN, GarlicBlock.WILD)
            .component(CLOVES, GarlicLooks.bredCloves(Looks.WILD))));
    public static final DeferredItem<Item> GARLIC_ROASTED_CLOVE = ITEMS.register("garlic_roasted_clove", () -> new RoastedCloveItem(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.6F).fast().build())
            .component(Foodways.STRAIN, GarlicBlock.WILD)
            .component(Foodways.WEIGHT, GarlicLooks.weight(Looks.WILD))
            .component(Foodways.IN_DISH, GarlicLooks.inDish(Looks.WILD, true))));
    public static final DeferredItem<Item> GARLIC_SEEDS = ITEMS.register("garlic_seeds", () -> new GarlicPlantingItem(
            GARLIC_PLANT.get(), true, new Item.Properties().component(Foodways.STRAIN, GarlicBlock.WILD)));
    /** The same from every plant: it says nothing about a strain that hasn't made a bulb yet, and they all stack. */
    public static final DeferredItem<Item> GARLIC_SCAPE = ITEMS.registerSimpleItem("garlic_scape", new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.3F).build()));

    public static final DeferredBlock<ThymeBlock> THYME_BUSH = BLOCKS.registerBlock("thyme_bush", ThymeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<ThymeBlock.Potted> POTTED_THYME = BLOCKS.registerBlock("potted_thyme", ThymeBlock.Potted::new,
            BlockBehaviour.Properties.of().noOcclusion().randomTicks().instabreak().pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThymeBlockEntity>> THYME_ENTITY =
            BLOCK_ENTITIES.register("thyme", () -> BlockEntityType.Builder.of(ThymeBlockEntity::new, THYME_BUSH.get(), POTTED_THYME.get()).build(null));
    public static final DeferredBlock<ThymeBunchBlock> THYME_BUNCH = BLOCKS.registerBlock("thyme_bunch", ThymeBunchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThymeBunchBlockEntity>> THYME_BUNCH_ENTITY =
            BLOCK_ENTITIES.register("thyme_bunch", () -> BlockEntityType.Builder.of(ThymeBunchBlockEntity::new, THYME_BUNCH.get()).build(null));

    public static final DeferredItem<Item> THYME_SPRIG = ITEMS.register("thyme_sprig", () -> new ThymeSprigItem(
            THYME_BUSH.get(), new Item.Properties()
            .component(Foodways.STRAIN, ThymeLooks.WILD)
            .component(Foodways.WEIGHT, ThymeLooks.WEIGHT)
            .component(Foodways.IN_DISH, ThymeLooks.inDish(Looks.WILD, false))));
    public static final DeferredItem<Item> DRIED_THYME = ITEMS.register("dried_thyme", () -> new ThymeSprigItem.Dried(new Item.Properties()
            .component(Foodways.STRAIN, ThymeLooks.WILD)
            .component(Foodways.WEIGHT, ThymeLooks.WEIGHT)
            .component(Foodways.IN_DISH, ThymeLooks.inDish(Looks.WILD, true))));

    // Beans, which are all legumes
    public static final DeferredBlock<BeanVineBlock> BEAN_VINE = BLOCKS.registerBlock("bean_vine", BeanVineBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE).randomTicks().noLootTable().sound(BeanVineBlock.SOUND));
    public static final DeferredBlock<BeanPlantBlock> BEAN_PLANT = BLOCKS.registerBlock("bean_plant", BeanPlantBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak().noLootTable()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BeanBlockEntity>> BEAN_ENTITY =
            BLOCK_ENTITIES.register("bean", () -> BlockEntityType.Builder.of(BeanBlockEntity::new, BEAN_VINE.get(), BEAN_PLANT.get()).build(null));

    public static final DeferredItem<Item> BEAN = ITEMS.register("bean", () -> new BeanItem(BEAN_PLANT.get(), new Item.Properties()
            .component(GENES, Bean.pure(BeanLooks.WILD).genes())
            .component(Foodways.STRAIN, BeanLooks.WILD)
            .component(Foodways.WEIGHT, BeanLooks.weight(Looks.WILD))
            .component(Foodways.IN_DISH, BeanLooks.inDish(Looks.WILD, false))));
    public static final DeferredItem<Item> GREEN_BEAN = ITEMS.register("green_bean", () -> new GreenBeanItem(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.3F).build())
            .component(Foodways.STRAIN, BeanLooks.seenOnPod(BeanLooks.WILD))
            .component(Foodways.WEIGHT, BeanLooks.POD_WEIGHT)
            .component(Foodways.IN_DISH, BeanLooks.inDish(Looks.WILD, true))));

    public static final DeferredItem<Item> POLLEN_FEATHER = ITEMS.register("pollen_feather",
            () -> new PollenFeatherItem(new Item.Properties().component(POLLEN, Bean.pure(BeanLooks.WILD))));
    public static final DeferredItem<Item> BEAN_BAG = ITEMS.register("bean_bag",
            () -> new BeanBagItem(new Item.Properties().stacksTo(1).component(BAG_CONTENTS, BagContents.EMPTY)));

    // Trees. The blocks are the same for all kinds, and the root knows which one it is
    public static final DeferredBlock<TrunkBlock> TREE_TRUNK = BLOCKS.registerBlock("tree_trunk", TrunkBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).randomTicks().noOcclusion().noLootTable()
                    .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<LimbBlock> TREE_LIMB = BLOCKS.registerBlock("tree_limb", LimbBlock::new,
            branch().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<TreeLeavesBlock> TREE_LEAVES = BLOCKS.registerBlock("tree_leaves", TreeLeavesBlock::new,
            branch().mapColor(MapColor.PLANT).strength(0.2F).sound(SoundType.AZALEA_LEAVES).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TreeBlockEntity>> TREE_ENTITY =
            BLOCK_ENTITIES.register("tree", () -> BlockEntityType.Builder.of(TreeBlockEntity::new, TREE_TRUNK.get()).build(null));

    private static BlockBehaviour.Properties branch() {
        return BlockBehaviour.Properties.of().noOcclusion().noLootTable().isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false);
    }

    private static Item.Properties fruit(TreeKind kind, boolean roasted) {
        return new Item.Properties()
                .component(Foodways.STRAIN, kind.getWild())
                .component(Foodways.WEIGHT, TreeLooks.weight(Looks.WILD))
                .component(Foodways.IN_DISH, TreeLooks.inDish(kind, Looks.WILD, roasted));
    }

    public static final DeferredItem<Item> CHESTNUT = ITEMS.register("chestnut",
            () -> new TreeItem.Seed(TreeKind.CHESTNUT, TREE_TRUNK.get(), fruit(TreeKind.CHESTNUT, false)));
    public static final DeferredItem<Item> ROASTED_CHESTNUT = ITEMS.register("roasted_chestnut",
            () -> new TreeItem.RoastedChestnut(fruit(TreeKind.CHESTNUT, true).food(TreeLooks.food(Looks.WILD))));
    public static final DeferredItem<Item> CHESTNUT_BRANCH = ITEMS.register("chestnut_branch",
            () -> new TreeItem.Cutting(TreeKind.CHESTNUT, new Item.Properties().component(Foodways.STRAIN, TreeKind.CHESTNUT.getWild())));
    public static final DeferredItem<Item> PLUM = ITEMS.register("plum",
            () -> new TreeItem.Plum(fruit(TreeKind.PLUM, false).food(TreeLooks.food(Looks.WILD))));
    public static final DeferredItem<Item> PLUM_HALF = ITEMS.register("plum_half",
            () -> new TreeItem.PlumHalf(fruit(TreeKind.PLUM, false).food(TreeLooks.halfFood(Looks.WILD))
                    .component(Foodways.WEIGHT, TreeLooks.weight(Looks.WILD) / 2)
                    .component(Foodways.CHOPPED_FROM, PLUM.getId())));
    public static final DeferredItem<Item> PLUM_PIT = ITEMS.register("plum_pit",
            () -> new TreeItem.Seed(TreeKind.PLUM, TREE_TRUNK.get(), new Item.Properties().component(Foodways.STRAIN, TreeKind.PLUM.getWild())));
    public static final DeferredItem<Item> PLUM_BRANCH = ITEMS.register("plum_branch",
            () -> new TreeItem.Cutting(TreeKind.PLUM, new Item.Properties().component(Foodways.STRAIN, TreeKind.PLUM.getWild())));

    static {
        TABS.register("plants", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.kithplants"))
                .icon(() -> CHILI.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(CHILI);
                    output.accept(CHILI_SEEDS);
                    output.accept(GARLIC_BULB);
                    output.accept(GARLIC_CLOVE);
                    output.accept(GARLIC_SEEDS);
                    output.accept(GARLIC_SCAPE);
                    output.accept(GARLIC_ROASTED_BULB);
                    output.accept(GARLIC_ROASTED_CLOVE);
                    output.accept(THYME_SPRIG);
                    output.accept(DRIED_THYME);
                    output.accept(BEAN);
                    BeanLooks.LEGUMES.forEach(legume -> output.accept(BeanItem.of(Bean.pure(legume), 1)));
                    output.accept(GREEN_BEAN);
                    output.accept(POLLEN_FEATHER);
                    output.accept(BEAN_BAG);
                    output.accept(CHESTNUT);
                    output.accept(ROASTED_CHESTNUT);
                    output.accept(CHESTNUT_BRANCH);
                    output.accept(PLUM);
                    output.accept(PLUM_HALF);
                    output.accept(PLUM_PIT);
                    output.accept(PLUM_BRANCH);
                }).build());
    }

    public KithPlants(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        TABS.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
        FEATURES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(ChiliBlock::onUse);
        NeoForge.EVENT_BUS.addListener(GarlicBlock::onUse);
        NeoForge.EVENT_BUS.addListener(ThymeBlock::onUse);
        NeoForge.EVENT_BUS.addListener(BeanBagItem::onPickup);
        modEventBus.addListener(TakeBeansPayload::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
