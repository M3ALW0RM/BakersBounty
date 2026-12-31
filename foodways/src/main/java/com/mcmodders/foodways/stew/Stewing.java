package com.mcmodders.foodways.stew;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Weight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** What can go in a stew, and putting Minecraft's own cauldron on a campfire to cook it in. */
@EventBusSubscriber(modid = Foodways.MODID)
public final class Stewing {

    private Stewing() {
    }

    /** Whether this goes in a stew. Anything does that is weighed, and dumplings. */
    public static boolean isIngredient(ItemStack stack) {
        if (Dumpling.is(stack)) {
            return true;
        }
        FoodIngredient ingredient = FoodIngredient.get(stack);
        return ingredient != null && ingredient.gramsFor(1) > 0 && Weight.of(stack) > 0;
    }

    /** What this is once it is in a stew. */
    public static Dish.Ingredient toIngredient(ItemStack stack) {
        return Dumpling.is(stack) ? ((Dumpling) stack.getItem()).getIngredient(stack) : Dish.Ingredient.of(stack);
    }

    /** Whether there is a stew here that an empty hand would stir further. */
    public static boolean needsStirring(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StewPotBlockEntity pot && pot.takesStirring();
    }

    /** Whether the held item would go on the campfire here. */
    public static boolean canPlacePot(ItemStack held, BlockState state) {
        return held.is(Items.CAULDRON) && (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
                && !state.getValue(CampfireBlock.WATERLOGGED);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        BlockState state = level.getBlockState(pos);
        if (!canPlacePot(stack, state) || player.isSpectator() || player.isSecondaryUseActive()
                || !player.mayUseItemAt(pos, Direction.UP, stack)) {
            return;
        }
        if (!level.isClientSide) {
            Block pot = (state.is(Blocks.CAMPFIRE) ? Foodways.STEW_POT : Foodways.SOUL_STEW_POT).get();
            level.setBlockAndUpdate(pos, pot.withPropertiesOf(state));
            level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 1, 0.7F);
            stack.consume(1, player);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
