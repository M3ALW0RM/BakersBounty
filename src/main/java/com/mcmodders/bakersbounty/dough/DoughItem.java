package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.stew.Dumpling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FastColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Raw dough. Holding use on it opens the shaping wheel (see ShapingWheelScreen), which can also reshape
 * dough that already has a shape. Balls also cook as dumplings in a stew. Shaped dough with starter in it is set down on a block to rise.
 */
public class DoughItem extends Item implements Dumpling {

    /** How long use must be held before the wheel opens. A shorter tap does nothing. */
    public static final int HOLD_TICKS = 5;

    /** Our dough pictures are about this color before the grains tint them. */
    private static final int DUMPLING_COLOR = 0xFFEBE1AD;

    private final Grind grind;
    private final DoughShape shape;
    private final boolean big;

    public DoughItem(Grind grind, DoughShape shape, boolean big, Properties properties) {
        super(properties);
        this.grind = grind;
        this.shape = shape;
        this.big = big;
    }

    public Grind getGrind() {
        return grind;
    }

    public DoughShape getShape() {
        return shape;
    }

    /** How much dough one of these is, in half balls. */
    public int getHalves() {
        return shape.getHalves(big);
    }

    public boolean isBig() {
        return big;
    }

    /** The dough with this grind, shape and size. Only flatbread comes in big. */
    public static Item get(Grind grind, DoughShape shape, boolean big) {
        boolean gritty = grind == Grind.GRITTY;
        return switch (shape) {
            case BALL -> (gritty ? ModItems.GRITTY_DOUGH_BALL : ModItems.COARSE_DOUGH_BALL).get();
            case FLATBREAD -> big
                    ? (gritty ? ModItems.GRITTY_FLAT_DOUGH : ModItems.COARSE_FLAT_DOUGH).get()
                    : (gritty ? ModItems.SMALL_GRITTY_FLAT_DOUGH : ModItems.SMALL_COARSE_FLAT_DOUGH).get();
            case TWIST -> (gritty ? ModItems.GRITTY_TWIST_DOUGH : ModItems.COARSE_TWIST_DOUGH).get();
            case LOAF -> (gritty ? ModItems.GRITTY_LOAF_DOUGH : ModItems.COARSE_LOAF_DOUGH).get();
            case LONG_LOAF -> (gritty ? ModItems.GRITTY_LONG_LOAF_DOUGH : ModItems.COARSE_LONG_LOAF_DOUGH).get();
            case BUN -> (gritty ? ModItems.GRITTY_BUN_DOUGH : ModItems.COARSE_BUN_DOUGH).get();
        };
    }

    @Override
    public boolean isDumpling(ItemStack stack) {
        return shape == DoughShape.BALL;
    }

    /** The grind makes no difference in a stew, but the grains do. */
    @Override
    public Dish.Ingredient getIngredient(ItemStack stack) {
        Blend blend = Blend.of(stack);
        return new Dish.Ingredient(ModItems.GRITTY_DOUGH_BALL.getId(),
                Optional.of(new InDish(0, Optional.empty(), FastColor.ARGB32.multiply(DUMPLING_COLOR, blend.getColor()) & 0xFFFFFF)), Optional.empty(),
                Stream.concat(blend.getFlours().stream().map(Dish.Ingredient::of), DoughTraits.getAdditions(stack.get(Foodways.DISH)).stream()).toList());
    }

    /** Such as "Wheat and Chestnut Dumpling". Those cooked before the flour was kept are just dumplings. */
    @Override
    public Component getName(Dish.Ingredient ingredient) {
        List<Component> grains = ingredient.mixedIn().stream().flatMap(mixed -> mixed.item().stream())
                .filter(FlourItem.class::isInstance).map(flour -> ((FlourItem) flour).getGrain().getName()).toList();
        Component dumpling = DishText.nameInDish(this);
        return grains.isEmpty() ? dumpling : Component.translatable("ingredient.bakersbounty.dumpling_of", DishText.listNames(grains), dumpling);
    }

    @Override
    public Component getName(ItemStack stack) {
        return DoughTraits.name(stack);
    }

    /** Sets shaped dough down to rise, as much of it as fits. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        BlockPos pos = shape == DoughShape.BALL || !Rise.hasStarter(stack) ? null : ModBlocks.DOUGH.get().findPlace(context);
        if (pos == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlock(pos, ModBlocks.DOUGH.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof DoughBlockEntity dough) {
                dough.setDown(context.getPlayer(), stack);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Holding use to fill a campfire or oven with shaped dough shouldn't end in the wheel popping up
        if (shape != DoughShape.BALL && isLookingAtFire(level, player)) {
            return InteractionResultHolder.pass(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    private static boolean isLookingAtFire(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        return hit.getType() == HitResult.Type.BLOCK && (level.getBlockState(hit.getBlockPos()).is(BlockTags.CAMPFIRES)
                || level.getBlockState(hit.getBlockPos()).is(ModBlocks.STONE_OVEN));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add((shape == DoughShape.BALL
                ? Component.translatable("tooltip.bakersbounty.dough.shape", Component.keybind("key.use"))
                : shape.getBakingPlace().copy()).withStyle(ChatFormatting.GRAY));
        if (shape == DoughShape.BALL) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.dough.dumpling").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(DoughTraits.describeFlour(grind, Blend.of(stack)).copy().withStyle(ChatFormatting.GRAY));
        Rise rise = Rise.of(stack);
        if (rise != null) {
            String key = shape == DoughShape.BALL ? "ball" : rise == Rise.DENSE && stack.get(ModDataComponents.RISEN.get()) > 0
                    ? "partly" : rise.name().toLowerCase(Locale.ROOT);
            tooltip.add(Component.translatable("tooltip.bakersbounty.dough.rise." + key).withStyle(ChatFormatting.GRAY));
        }
        if (Rustic.is(stack)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.rustic").withStyle(ChatFormatting.GRAY));
        }
        Scoring scoring = Scoring.of(stack);
        if (scoring != null) {
            tooltip.add(scoring.describe().copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
