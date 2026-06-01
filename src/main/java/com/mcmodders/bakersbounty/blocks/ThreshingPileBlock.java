package com.mcmodders.bakersbounty.blocks;

import com.mcmodders.bakersbounty.blockentities.ThreshingPileBlockEntity;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class ThreshingPileBlock extends BaseEntityBlock {

    public static final MapCodec<ThreshingPileBlock> CODEC = simpleCodec(ThreshingPileBlock::new);
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 8);

    private static final VoxelShape[] SHAPES = new VoxelShape[9];
    static {
        for (int i = 1; i <= 8; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, i * 2, 16);
        }
    }

    public ThreshingPileBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LAYERS, 1));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(LAYERS)];
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.isEmptyBlock(pos.below());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ItemStack heldItem = player.getMainHandItem();
        boolean isFlail = heldItem.is(Items.STICK);
        boolean isEmpty = heldItem.isEmpty();

        if (!isFlail && !isEmpty) return InteractionResult.PASS;

        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ThreshingPileBlockEntity pile) {
                String topGrain = pile.removeTopGrain();

                if (isFlail) {
                    int seeds = level.random.nextInt(2) + 3;
                    ItemStack seedDrop = topGrain.equals(ThreshingPileBlockEntity.GRAIN_EINKORN)
                            ? new ItemStack(ModItems.EINKORN_SEEDS.get(), seeds)
                            : new ItemStack(Items.WHEAT_SEEDS, seeds);
                    Block.popResource(level, pos, seedDrop);
                } else {
                    Item sheafItem = topGrain.equals(ThreshingPileBlockEntity.GRAIN_EINKORN)
                            ? ModItems.DRIED_EINKORN_SHEAF.get()
                            : ModItems.DRIED_WHEAT_SHEAF.get();
                    player.getInventory().add(new ItemStack(sheafItem));
                }

                int newLayers = state.getValue(LAYERS) - 1;
                if (newLayers <= 0) {
                    level.removeBlock(pos, false);
                } else {
                    level.setBlock(pos, state.setValue(LAYERS, newLayers), 3);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ThreshingPileBlockEntity pile) {
                pile.dropContents(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThreshingPileBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return null;
    }
}
