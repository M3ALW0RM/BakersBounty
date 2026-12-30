package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliBlockEntity;
import com.mcmodders.kithplants.chili.ChiliItem;
import com.mcmodders.kithplants.chili.ChiliLooks;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import javax.annotation.Nullable;

@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class PlantsClient {

    /** In the plant's part models: 0 for leaves and stems, and 1 for the chili. */
    private static final int CHILI_TINT = 1;
    private static final int DEEPER = 0xFFB4DC8C;
    private static final int WHITE = 0xFFFFFFFF;

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(KithPlants.CHILI.get(), KithPlants.id("looks"),
                (stack, level, entity, seed) -> getIcon(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks())));
    }

    /** Picks one of the icons: three sizes of the first form, then of the next. */
    private static float getIcon(Looks looks) {
        return ChiliLooks.form(looks) * 3 + ChiliLooks.size(looks);
    }

    @SubscribeEvent
    public static void registerParts(ModelEvent.RegisterAdditional event) {
        ChiliModel.parts().forEach(event::register);
    }

    @SubscribeEvent
    public static void assemblePlants(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : KithPlants.CHILI_PLANT.get().getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                    (location, model) -> new ChiliModel(model, event.getModels()));
        }
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(PlantsClient::getPlantColor, KithPlants.CHILI_PLANT.get());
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

    private static int multiply(int grass) {
        return FastColor.ARGB32.multiply(FastColor.ARGB32.opaque(grass), DEEPER);
    }

    /** The chili is the first layer of its icon. How far it got on the plant depends on the place, so it isn't kept. */
    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? ChiliLooks.itemColor(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks(), ChiliItem.isGreen(stack)) : WHITE, KithPlants.CHILI);
    }
}
