package com.mcmodders.foodways.client;

import com.mcmodders.foodways.ChoppedItem;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Weight;
import com.mcmodders.foodways.meal.Meals;
import com.mcmodders.foodways.stew.Dumpling;
import com.mcmodders.foodways.stew.StewItem;
import com.mcmodders.foodways.stew.StewPotBlock;
import com.mcmodders.foodways.stew.StewPotBlockEntity;
import com.mcmodders.foodways.stew.Stewing;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Draws stew, and shows what an ingredient would do to it before it goes in. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class StewClient {

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            SettingRenderer.register(Foodways.STEW.get(), StewRenderer::renderBowl);
            // Its model shows fewer pieces for a soup
            ItemProperties.register(Foodways.STEW.get(), Foodways.id("soup"), (stack, level, holder, seed) ->
                    stack.has(Foodways.DISH) && StewItem.isSoup(stack.get(Foodways.DISH)) ? 1 : 0);
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Foodways.STEW_POT_ENTITY.get(), StewRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Foodways.id("stew"), StewClient::render);
    }

    /** Whether the text at the crosshair is about stew here, and not about the meal that could be had around the fire. */
    static boolean isAbove(Level level, BlockPos pos, ItemStack held) {
        return level.getBlockEntity(pos) instanceof StewPotBlockEntity pot && (pot.isCooking() || !held.isEmpty()
                || Meals.findSettings(level, pos).isEmpty() || Meals.isInMeal(level, pos));
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        Level level = minecraft.level;
        BlockPos pos = hit.getBlockPos();
        ItemStack held = minecraft.player.getMainHandItem();
        if (Stewing.canPlacePot(held, level.getBlockState(pos))) {
            OverlayPanel.draw(graphics, List.of(Component.translatable("overlay.foodways.stew.place")));
        }
        if (!(level.getBlockEntity(pos) instanceof StewPotBlockEntity pot) || !isAbove(level, pos, held)) {
            return;
        }
        List<Component> lines = getLines(pot, minecraft.player, held);
        if (Stewing.isIngredient(held)) {
            OverlayPanel.draw(graphics, lines);
        } else if (!pot.isCooking()) {
            OverlayPanel.drawBelow(graphics, lines);
        } else if (pot.getBlockState().getValue(StewPotBlock.LIT) && pot.isStirred()) {
            lines.add(Component.translatable("overlay.foodways.stew.simmer").withStyle(ChatFormatting.GRAY));
            OverlayPanel.drawBelow(graphics, lines, lines.size() - 1, pot.getSimmered());
        } else if (pot.getBlockState().getValue(StewPotBlock.LIT)) {
            lines.add(Component.translatable("overlay.foodways.stew.stir", pot.getStirs(), pot.getStirsNeeded()).withStyle(ChatFormatting.GRAY));
            OverlayPanel.drawBelow(graphics, lines, lines.size() - 1, (float) pot.getStirs() / pot.getStirsNeeded());
        } else {
            lines.add(Component.translatable("overlay.foodways.stew.no_fire").withStyle(ChatFormatting.GRAY));
            OverlayPanel.drawBelow(graphics, lines);
        }
    }

    private static List<Component> getLines(StewPotBlockEntity pot, Player player, ItemStack held) {
        List<Component> lines = new ArrayList<>();
        Dish dish = pot.getDish();
        if (Stewing.isIngredient(held)) {
            Component problem = pot.getProblemAdding(player, held);
            if (problem != null) {
                lines.add(problem.copy().withStyle(ChatFormatting.RED));
            } else {
                addAmount(lines, pot, player, held);
                if (StewItem.is(Stewing.toIngredient(held), Foodways.THICKENERS)) {
                    lines.add(Component.translatable("overlay.foodways.stew.thickens").withStyle(ChatFormatting.GRAY));
                }
                dish = pot.getDishWith(held);
            }
        }
        if (!dish.items().isEmpty()) {
            lines.add(StewItem.getName(dish));
            lines.add(DishText.describe(dish));
            if (StewItem.lacksThickener(dish) && pot.getBowls() == pot.getMaxBowls()) {
                lines.add(Component.translatable("overlay.foodways.stew.no_thickener").withStyle(ChatFormatting.GRAY));
            }
        }
        lines.add(getStatus(pot).withStyle(ChatFormatting.GRAY));
        if (pot.getWater() == 0 && held.isEmpty()) {
            lines.add(Component.translatable("overlay.foodways.stew.lift", Component.keybind("key.sneak")).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** How much of it would go in, and what would be left over. */
    private static void addAmount(List<Component> lines, StewPotBlockEntity pot, Player player, ItemStack held) {
        if (Dumpling.is(held)) {
            lines.add(Component.translatable("overlay.foodways.stew.add_dumplings", Dumpling.getItemsFor(pot.getMaxBowls()), held.getHoverName()));
            return;
        }
        int grams = pot.getGrams(held);
        int leftover = Weight.leftover(player, held, grams);
        lines.add(Component.translatable("overlay.foodways.stew.add", Weight.describe(grams), held.getHoverName()));
        if (leftover > 0) {
            lines.add(Component.translatable("overlay.foodways.stew.leftover", Weight.describe(leftover),
                    ChoppedItem.of(held, Weight.STEP).getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static MutableComponent getStatus(StewPotBlockEntity pot) {
        if (pot.isReady()) {
            return Component.translatable("overlay.foodways.stew.ready", pot.getBowls(), pot.getMaxBowls());
        }
        return pot.getAdditions() == 0
                ? Component.translatable("overlay.foodways.stew.water", pot.getWater(), StewPotBlockEntity.MAX_WATER, pot.getMaxBowls())
                : Component.translatable("overlay.foodways.stew.status", pot.getAdditions(), StewPotBlockEntity.MAX_ADDITIONS, pot.getMaxBowls());
    }
}
