package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.client.renderer.DoughBlockEntityRenderer;
import com.mcmodders.bakersbounty.client.renderer.QuernBlockEntityRenderer;
import com.mcmodders.bakersbounty.client.renderer.StarterRenderer;
import com.mcmodders.bakersbounty.client.renderer.StoneOvenRenderer;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.client.IngredientColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.List;

@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class ClientEvents {

    private static final int BAKE_LAYER = 3;
    private static final ResourceLocation LOAF_FORM = ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "loaf_form");
    private static final ResourceLocation GRITTY = ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "gritty");
    /** Risen loaves with less lift than this have a flatter icon. */
    private static final float LOW_LIFT = 0.8F;

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ItemBlockRenderTypes.setRenderLayer(ModBlocks.EINKORN_CROP.get(), RenderType.cutout());
        event.enqueueWork(() -> {
            for (ItemLike loaf : List.of(ModItems.GRITTY_LOAF_DOUGH, ModItems.COARSE_LOAF_DOUGH, ModItems.GRITTY_LOAF, ModItems.COARSE_LOAF)) {
                ItemProperties.register(loaf.asItem(), LOAF_FORM, (stack, level, entity, seed) -> getLoafForm(stack));
            }
            for (ItemLike flour : List.of(ModItems.WHEAT_FLOUR, ModItems.EINKORN_FLOUR, ModItems.WHEAT_FLOUR_SAC, ModItems.EINKORN_FLOUR_SAC)) {
                ItemProperties.register(flour.asItem(), GRITTY, (stack, level, entity, seed) -> Grind.of(stack) == Grind.GRITTY ? 1 : 0);
            }
        });
    }

    /** Picks the model of a loaf: 1 is small and dense, 2 is spread out flat, 3 is risen but low. */
    private static float getLoafForm(ItemStack stack) {
        Rise rise = Rise.of(stack);
        return rise == Rise.DENSE ? 1 : rise == Rise.TANGY ? 2 : Blend.of(stack).getLift() < LOW_LIFT ? 3 : 0;
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.QUERN.get(), QuernBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DOUGH.get(), DoughBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STARTER.get(), StarterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STONE_OVEN.get(), StoneOvenRenderer::new);
        StoneOvenRenderer.registerLoaves();
        ItemBlockRenderTypes.setRenderLayer(ModBlocks.QUERN.get(), RenderType.cutout());
    }

    /** The first layer is colored by the grains. The flecks on the icons are layers 1 and 2 of the item models. On bread, layer 3 shows how it was baked. */
    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(ClientEvents::getLayerColor,
                ModItems.GRITTY_DOUGH_BALL, ModItems.SMALL_GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_TWIST_DOUGH,
                ModItems.SMALL_GRITTY_FLATBREAD, ModItems.GRITTY_FLATBREAD, ModItems.GRITTY_TWIST,
                ModItems.COARSE_DOUGH_BALL, ModItems.SMALL_COARSE_FLAT_DOUGH, ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_TWIST_DOUGH,
                ModItems.SMALL_COARSE_FLATBREAD, ModItems.COARSE_FLATBREAD, ModItems.COARSE_TWIST,
                ModItems.GRITTY_LOAF_DOUGH, ModItems.COARSE_LOAF_DOUGH, ModItems.GRITTY_LOAF, ModItems.COARSE_LOAF);
    }

    private static int getLayerColor(ItemStack stack, int layer) {
        if (layer < 1) {
            return Blend.of(stack).getColor();
        }
        if (layer == BAKE_LAYER) {
            return Bake.of(stack).getTint();
        }
        List<Item> additions = DoughTraits.getAdditions(stack.get(Foodways.DISH));
        // Without that ingredient the layer is see-through
        return layer <= additions.size() ? IngredientColors.get(additions.get(layer - 1), 0) : 0;
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "block/quern_millstone_top")));
    }
}