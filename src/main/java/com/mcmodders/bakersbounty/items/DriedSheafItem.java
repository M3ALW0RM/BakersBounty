package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.blockentities.ThreshingPileBlockEntity;
import com.mcmodders.bakersbounty.blocks.ThreshingPileBlock;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class DriedSheafItem extends Item {

    private final String grainType;

    public DriedSheafItem(String grainType, Properties properties) {
        super(properties);
        this.grainType = grainType;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP) return InteractionResult.PASS;

        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (clickedState.is(ModBlocks.THRESHING_PILE.get())) {
            int layers = clickedState.getValue(ThreshingPileBlock.LAYERS);
            if (layers >= 8) return InteractionResult.FAIL;
            if (!level.isClientSide) {
                BlockEntity be = level.getBlockEntity(clickedPos);
                if (be instanceof ThreshingPileBlockEntity pile) {
                    pile.addGrain(grainType);
                    level.setBlock(clickedPos, clickedState.setValue(ThreshingPileBlock.LAYERS, layers + 1), 3);
                    if (player != null && !player.isCreative()) stack.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos placePos = clickedPos.above();
        if (!level.getBlockState(placePos).canBeReplaced()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            level.setBlock(placePos, ModBlocks.THRESHING_PILE.get().defaultBlockState(), 3);
            BlockEntity be = level.getBlockEntity(placePos);
            if (be instanceof ThreshingPileBlockEntity pile) {
                pile.addGrain(grainType);
            }
            if (player != null && !player.isCreative()) stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
