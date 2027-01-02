package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.client.RoastRenderer;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.BeanBlockEntity;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mcmodders.kithplants.bean.BeanPart;
import com.mcmodders.kithplants.bean.PollenFeatherItem;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliBlockEntity;
import com.mcmodders.kithplants.chili.ChiliItem;
import com.mcmodders.kithplants.chili.ChiliLooks;
import com.mcmodders.kithplants.garlic.GarlicBlock;
import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.thyme.ThymeBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeBunchBlock;
import com.mcmodders.kithplants.thyme.ThymeBunchBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeLooks;
import com.mcmodders.kithplants.thyme.ThymeSide;
import com.mcmodders.kithplants.tree.Branch;
import com.mcmodders.kithplants.tree.TreeKind;
import com.mcmodders.kithplants.tree.TreeLooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class PlantsClient {

    /** As on a tree before it is ripe. */
    private static final int UNPROVEN_FRUIT = 0xFF8FA650;

    /** In the plant's part models: 0 for leaves and stems, and 1 for the chili. */
    private static final int CHILI_TINT = 1;
    /** The layer in the icons that has them. */
    private static final int GARLIC_STREAKS = 2;
    private static final int DEEPER = 0xFFB4DC8C;
    private static final int DRY_LEAVES = 0xFFD9BE62;
    private static final float ROASTED = 0.4F;
    private static final int WHITE = 0xFFFFFFFF;

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(KithPlants.CHILI.get(), KithPlants.id("looks"),
                    (stack, level, entity, seed) -> getIcon(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks()));
            for (ItemLike garlic : List.of(KithPlants.GARLIC_BULB, KithPlants.GARLIC_CLOVE, KithPlants.GARLIC_ROASTED_BULB, KithPlants.GARLIC_ROASTED_CLOVE)) {
                ItemProperties.register(garlic.asItem(), KithPlants.id("looks"),
                        (stack, level, entity, seed) -> getGarlicIcon(stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks()));
            }
            for (ItemLike thyme : List.of(KithPlants.THYME_SPRIG, KithPlants.DRIED_THYME)) {
                ItemProperties.register(thyme.asItem(), KithPlants.id("looks"), (stack, level, entity, seed) -> ThymeLooks.isEdged(ThymeLooks.of(stack)) ? 1 : 0);
            }
            ItemProperties.register(KithPlants.BEAN.get(), KithPlants.id("looks"), (stack, level, entity, seed) -> getBeanIcon(BeanLooks.of(stack).looks()));
            ItemProperties.register(KithPlants.GREEN_BEAN.get(), KithPlants.id("looks"), (stack, level, entity, seed) -> BeanLooks.shape(BeanLooks.of(stack).looks()));
            for (TreeKind kind : TreeKind.values()) {
                registerFruitSize(kind.getFruit(), kind);
            }
            registerFruitSize(KithPlants.ROASTED_CHESTNUT.get(), TreeKind.CHESTNUT);
            registerFruitSize(KithPlants.PLUM_HALF.get(), TreeKind.PLUM);
            RoastRenderer.register(KithPlants.GARLIC_BULB.get(), GarlicModel::renderRoast);
            RoastRenderer.register(KithPlants.CHESTNUT.get(), TreeModel::renderRoast);
        });
    }

    private static void registerFruitSize(Item fruit, TreeKind kind) {
        ItemProperties.register(fruit, KithPlants.id("looks"), (stack, level, entity, seed) -> TreeLooks.size(TreeLooks.of(stack, kind).looks()));
    }

    /** Picks one of the icons: three sizes of the first form, then of the next. */
    private static float getIcon(Looks looks) {
        return ChiliLooks.form(looks) * 3 + ChiliLooks.size(looks);
    }

    /** Three sizes with a plain skin, then the same with streaks. */
    private static float getGarlicIcon(Looks looks) {
        return (GarlicLooks.isStreaked(looks) ? 3 : 0) + GarlicLooks.size(looks);
    }

    /** By legume, then size. The spots are drawn by {@link SpottedBeanModel}. */
    private static float getBeanIcon(Looks looks) {
        return BeanLooks.KINDS.indexOf(BeanLooks.legume(looks)) * BeanLooks.SIZES + BeanLooks.size(looks);
    }

    @SubscribeEvent
    public static void registerParts(ModelEvent.RegisterAdditional event) {
        ChiliModel.parts().forEach(event::register);
        GarlicModel.parts().forEach(event::register);
        ThymeModel.parts().forEach(event::register);
        TreeModel.parts().forEach(event::register);
        BeanModel.parts().forEach(event::register);
    }

    @SubscribeEvent
    public static void assemblePlants(ModelEvent.ModifyBakingResult event) {
        assemble(event, KithPlants.CHILI_PLANT.get(), ChiliModel::new);
        assemble(event, KithPlants.GARLIC_PLANT.get(), GarlicModel::new);
        assemble(event, KithPlants.THYME_BUSH.get(), ThymeModel::new);
        assemble(event, KithPlants.POTTED_THYME.get(), ThymeModel::new);
        assemble(event, KithPlants.THYME_BUNCH.get(), ThymeBunchModel::new);
        assemble(event, KithPlants.BEAN_VINE.get(), BeanModel::new);
        assemble(event, KithPlants.BEAN_PLANT.get(), BeanModel::new);
        event.getModels().computeIfPresent(ModelResourceLocation.inventory(KithPlants.BEAN.getId()), (location, original) -> new SpottedBeanModel(original));
        assemble(event, KithPlants.TREE_TRUNK.get(), TreeModel::new);
        assemble(event, KithPlants.TREE_LIMB.get(), TreeModel::new);
        assemble(event, KithPlants.TREE_LEAVES.get(), TreeModel::new);
    }

    private static void assemble(ModelEvent.ModifyBakingResult event, Block plant,
                                 BiFunction<BakedModel, Map<ModelResourceLocation, BakedModel>, BakedModel> model) {
        for (BlockState state : plant.getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                    (location, original) -> model.apply(original, event.getModels()));
        }
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(PlantsClient::getPlantColor, KithPlants.CHILI_PLANT.get());
        event.register(PlantsClient::getGarlicColor, KithPlants.GARLIC_PLANT.get());
        event.register(PlantsClient::getThymeColor, KithPlants.THYME_BUSH.get(), KithPlants.POTTED_THYME.get());
        event.register(PlantsClient::getBunchColor, KithPlants.THYME_BUNCH.get());
        event.register(PlantsClient::getBeanColor, KithPlants.BEAN_VINE.get(), KithPlants.BEAN_PLANT.get());
        event.register(PlantsClient::getTreeColor, KithPlants.TREE_TRUNK.get(), KithPlants.TREE_LIMB.get(), KithPlants.TREE_LEAVES.get());
    }

    /** Leaves and stems take the color of the grass around them, only deeper, so that the plant stands out. */
    private static int getPlantColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        if (level == null || pos == null) {
            return multiply(GrassColor.getDefaultColor());
        }
        ChiliBlockEntity.View view = level.getModelData(ChiliBlock.getRoot(pos, state)).get(ChiliBlockEntity.VIEW);
        return tint == CHILI_TINT && view != null ? ChiliLooks.color(view.looks(), view.off(), state.getValue(ChiliBlock.AGE))
                : multiply(BiomeColors.getAverageGrassColor(level, pos));
    }

    private static int getGarlicColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        int leaves = multiply(level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos));
        GarlicBlockEntity.View view = level == null || pos == null || tint < 0 ? null : level.getModelData(pos).get(GarlicBlockEntity.VIEW);
        GarlicBlockEntity.Shown plant = view == null ? null : view.at(tint / GarlicModel.TINTS);
        return plant == null ? leaves : switch (tint % GarlicModel.TINTS) {
            case GarlicModel.SKIN_TINT -> GarlicLooks.skinColor(plant.looks());
            case GarlicModel.STREAK_TINT -> GarlicLooks.streakColor(plant.looks());
            case GarlicModel.DRY_TINT -> DRY_LEAVES;
            default -> leaves;
        };
    }

    private static int getThymeColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        int leaves = multiply(level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos));
        ThymeBlockEntity.View view = level == null || pos == null ? null : level.getModelData(pos).get(ThymeBlockEntity.VIEW);
        if (view == null) {
            return leaves;
        }
        return switch (tint) {
            case ThymeModel.FLOWER_TINT -> ThymeLooks.flowerColor(view.looks());
            case ThymeModel.ODD_TINT -> view.sides().stream().map(ThymeSide::odd).flatMap(Optional::stream).findFirst()
                    .map(looks -> ThymeLooks.leafColor(looks, leaves)).orElse(leaves);
            default -> ThymeLooks.leafColor(view.looks(), leaves);
        };
    }

    private static int getBeanColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        int leaves = multiply(level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos));
        if (level == null || pos == null) {
            return leaves;
        }
        if (tint < BeanModel.TINTS) {
            Block fence = level.getModelData(pos).get(BeanBlockEntity.FENCE);
            return fence == null ? WHITE : Minecraft.getInstance().getBlockColors().getColor(fence.defaultBlockState(), level, pos, tint);
        }
        BeanBlockEntity.View view = level.getModelData(BeanPart.getFoot(pos, state)).get(BeanBlockEntity.VIEW);
        return view == null ? leaves : BeanModel.getColor(view, tint, leaves);
    }

    private static int getBunchColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        ThymeBunchBlockEntity.View view = level == null || pos == null ? null : level.getModelData(pos).get(ThymeBunchBlockEntity.VIEW);
        return ThymeLooks.leafColor(view == null ? Looks.WILD : view.looks(), state.getValue(ThymeBunchBlock.DRY));
    }

    private static int getTreeColor(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tint) {
        int grass = level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos);
        Branch branch = level == null || pos == null ? null : TreeModel.getBranch(level, pos, state);
        // A sapling doesn't tell what its leaves will be like
        return branch == null ? TreeLooks.leafColor(Looks.WILD, grass)
                : tint == TreeModel.FRUIT_TINT ? TreeLooks.fruitColor(branch.kind(), branch.strain().looks()) : TreeLooks.leafColor(branch.strain().looks(), grass);
    }

    private static int multiply(int grass) {
        return FastColor.ARGB32.multiply(FastColor.ARGB32.opaque(grass), DEEPER);
    }

    /** The chili is the first layer of its icon. How far it got on the plant depends on the place, so it isn't kept. */
    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? ChiliLooks.itemColor(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks(), ChiliItem.isGreen(stack)) : WHITE, KithPlants.CHILI);
        event.register((stack, layer) -> {
            Looks looks = stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks();
            float roasted = stack.is(KithPlants.GARLIC_ROASTED_BULB) || stack.is(KithPlants.GARLIC_ROASTED_CLOVE) ? 1 : 0;
            return switch (layer) {
                case 0 -> GarlicLooks.roast(GarlicLooks.skinColor(looks), roasted);
                case GARLIC_STREAKS -> GarlicLooks.roast(GarlicLooks.streakColor(looks), roasted);
                default -> WHITE;
            };
        }, KithPlants.GARLIC_BULB, KithPlants.GARLIC_CLOVE, KithPlants.GARLIC_ROASTED_BULB, KithPlants.GARLIC_ROASTED_CLOVE);
        event.register((stack, layer) -> layer == 0 ? ThymeLooks.leafColor(ThymeLooks.of(stack), stack.is(KithPlants.DRIED_THYME)) : WHITE,
                KithPlants.THYME_SPRIG, KithPlants.DRIED_THYME);
        event.register((stack, layer) -> layer == 0 ? BeanLooks.beanColor(BeanLooks.of(stack).looks()) : BeanLooks.markColor(BeanLooks.of(stack).looks()), KithPlants.BEAN);
        event.register((stack, layer) -> layer == 0 ? BeanLooks.podColor(BeanLooks.of(stack).looks(), false) : WHITE, KithPlants.GREEN_BEAN);
        event.register((stack, layer) -> layer == 1 ? BeanLooks.flowerColor(PollenFeatherItem.getPollen(stack).strain().looks()) : WHITE, KithPlants.POLLEN_FEATHER);
        for (TreeKind kind : TreeKind.values()) {
            event.register((stack, layer) -> layer == 0 ? TreeLooks.fruitColor(kind, TreeLooks.of(stack, kind).looks()) : WHITE, kind.getFruit());
            event.register((stack, layer) -> layer == 0 ? TreeLooks.leafColor(TreeLooks.of(stack, kind).looks(), GrassColor.getDefaultColor())
                    : layer == 2 && !stack.has(KithPlants.UNPROVEN) ? TreeLooks.fruitColor(kind, TreeLooks.of(stack, kind).looks()) : layer == 2 ? UNPROVEN_FRUIT : WHITE, kind.getBranch());
        }
        event.register((stack, layer) -> layer == 0 ? TreeLooks.fruitColor(TreeKind.PLUM, TreeLooks.of(stack, TreeKind.PLUM).looks()) : WHITE, KithPlants.PLUM_HALF);
        event.register((stack, layer) -> layer == 0 ? GarlicLooks.roast(TreeLooks.fruitColor(TreeKind.CHESTNUT, TreeLooks.of(stack, TreeKind.CHESTNUT).looks()), ROASTED) : WHITE,
                KithPlants.ROASTED_CHESTNUT);
    }
}
