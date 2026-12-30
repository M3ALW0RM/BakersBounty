package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Starter;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.SickleItem;
import com.mcmodders.bakersbounty.items.StarterItem;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mcmodders.foodways.ChoppedItem;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Weight;
import com.mcmodders.foodways.client.OverlayPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Shows above the crosshair how the dough being looked at would taste, with the held ingredient in it.
 * That way the result is known before anything is used up. Below it, how shaped dough is rising.
 */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class DoughOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "dough"), DoughOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft)
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof DoughBlockEntity dough)) {
            return;
        }
        if (dough.getKneads() > 0) {
            if (dough.hasStarter()) {
                drawRising(graphics, dough);
            }
            return;
        }

        OverlayPanel.draw(graphics, getLines(dough, minecraft.player.getMainHandItem()));
    }

    /** What it would bake into if it was picked up now, and how it is rising. */
    private static void drawRising(GuiGraphics graphics, DoughBlockEntity dough) {
        if (!dough.isShaped()) {
            OverlayPanel.drawBelow(graphics, List.of(text("with_starter")));
            return;
        }
        List<Component> lines = new ArrayList<>();
        bake(dough.getLevel(), dough.getContents()).ifPresent(bread -> {
            lines.add(bread.getHoverName());
            if (bread.has(Foodways.SLICES)) {
                lines.add(Component.translatable("tooltip.bakersbounty.slices", bread.get(Foodways.SLICES)).withStyle(ChatFormatting.GRAY));
            }
        });
        if (dough.getScoring() != null) {
            lines.add(dough.getScoring().describe().copy().withStyle(ChatFormatting.GRAY));
        } else if (dough.canScore() && Minecraft.getInstance().player.getMainHandItem().getItem() instanceof SickleItem) {
            lines.add(Component.translatable("overlay.bakersbounty.dough.score", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
        }
        Rise rise = Rise.at(dough.getRisen());
        if (rise == Rise.DENSE) {
            int barLine = lines.size();
            lines.add(text(dough.isWarm() ? "rising_warm" : "rising"));
            lines.add(text(dough.isWarm() ? "warm" : "not_warm"));
            OverlayPanel.drawBelow(graphics, lines, barLine, dough.getRisen() / Rise.RISEN.getFrom());
            return;
        }
        lines.add(text(rise == Rise.RISEN ? "risen" : "tangy"));
        OverlayPanel.drawBelow(graphics, lines);
    }

    private static Component text(String key) {
        return Component.translatable("overlay.bakersbounty.dough." + key).withStyle(ChatFormatting.GRAY);
    }

    /** The bread that this dough makes. Asks the recipe, so it is always right. */
    public static Optional<ItemStack> bake(Level level, ItemStack dough) {
        SingleRecipeInput input = new SingleRecipeInput(dough);
        return Stream.<RecipeType<? extends AbstractCookingRecipe>>of(RecipeType.CAMPFIRE_COOKING, ModRecipes.OVEN_BAKING_TYPE.get())
                .flatMap(type -> level.getRecipeManager().getRecipeFor(type, input, level).stream())
                .findFirst()
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()));
    }

    /** What the blend is, also with the held flour on top, and what it does as long as it can still change. */
    private static void addFlour(List<Component> lines, DoughBlockEntity dough, ItemStack held) {
        Blend blend = dough.getBlend();
        boolean adding = false;
        if (held.getItem() instanceof FlourItem flour && dough.getBalls() < DoughBlockEntity.MAX_BALLS) {
            Component problem = dough.getProblemAddingFlour(Minecraft.getInstance().player, held);
            if (problem == null) {
                lines.add(Component.translatable("overlay.bakersbounty.dough.add", Grain.FLOUR_PER_BALL, held.getHoverName()));
                blend = dough.getBlendWith(flour.getGrain());
                adding = true;
            } else {
                lines.add(problem.copy().withStyle(ChatFormatting.RED));
            }
        }
        lines.add(DoughTraits.describeFlour(dough.getGrind(), blend));
        if (adding || dough.getWater() == 0) {
            lines.add(Component.translatable("overlay.bakersbounty.dough.kneads", blend.getKneads()).withStyle(ChatFormatting.GRAY));
            bakeRisenLoaf(dough, blend).ifPresent(bread ->
                    lines.add(Component.translatable("overlay.bakersbounty.dough.loaf", bread.get(Foodways.SLICES)).withStyle(ChatFormatting.GRAY)));
        }
    }

    /** The risen loaf that flour like this makes, without anything in it. */
    private static Optional<ItemStack> bakeRisenLoaf(DoughBlockEntity dough, Blend blend) {
        return bake(dough.getLevel(), new DoughTraits(blend, false, null, Rise.RISEN.getPercent())
                .applyTo(new ItemStack(DoughItem.get(dough.getGrind(), DoughShape.LOAF, false))));
    }

    private static List<Component> getLines(DoughBlockEntity dough, ItemStack held) {
        List<Component> lines = new ArrayList<>();
        Dish dish = dough.getDish();
        addFlour(lines, dough, held);
        if (DoughBlockEntity.isAddition(held) && !dough.hasAddition(held)) {
            Component problem = dough.getProblemAdding(Minecraft.getInstance().player, held);
            if (problem != null) {
                lines.add(problem.copy().withStyle(ChatFormatting.RED));
            } else {
                int grams = dough.getGrams(held);
                int leftover = Weight.leftover(Minecraft.getInstance().player, held, grams);
                lines.add(Component.translatable("overlay.bakersbounty.dough.add_grams", Weight.describe(grams), held.getHoverName()));
                if (leftover > 0) {
                    lines.add(Component.translatable("overlay.bakersbounty.dough.leftover", Weight.describe(leftover),
                            ChoppedItem.of(held, Weight.STEP).getHoverName()).withStyle(ChatFormatting.GRAY));
                }
                dish = dough.getDishWith(held);
            }
        }
        if (held.getItem() instanceof StarterItem && !dough.hasStarter()) {
            Component problem = dough.getProblemAddingStarter(Minecraft.getInstance().player, held);
            lines.add(problem == null ? Component.translatable("overlay.bakersbounty.dough.add_starter", dough.getBalls(), Starter.MAX_PORTIONS)
                    : problem.copy().withStyle(ChatFormatting.RED));
            lines.add(text("starter_effect"));
        } else if (dough.hasStarter()) {
            lines.add(text("with_starter"));
        }
        if (dish != null) {
            lines.add(DishText.describe(dish));
        }
        return lines;
    }
}
