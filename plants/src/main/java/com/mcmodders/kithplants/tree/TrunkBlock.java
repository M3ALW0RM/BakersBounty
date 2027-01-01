package com.mcmodders.kithplants.tree;

import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

import javax.annotation.Nullable;

/**
 * The trunk of a tree. The lowest block of it is the root, which has the {@link TreeBlockEntity} and is also the whole
 * sapling. Hitting or using a trunk shakes the tree.
 */
public class TrunkBlock extends Block implements EntityBlock, BonemealableBlock, TreePart {

    public static final MapCodec<TrunkBlock> CODEC = simpleCodec(TrunkBlock::new);

    /** Above the root. */
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 0, TreeShape.TALLEST - 1);
    /** 0 is a sapling. */
    public static final IntegerProperty THICKNESS = IntegerProperty.create("thickness", 0, 4);

    /** By thickness, in pixels. */
    private static final int[] WIDTHS = {8, 4, 7, 10, 14};
    private static final VoxelShape[] SHAPES = new VoxelShape[WIDTHS.length];

    static {
        for (int i = 0; i < WIDTHS.length; i++) {
            double edge = 8 - WIDTHS[i] / 2.0;
            SHAPES[i] = box(edge, 0, edge, 16 - edge, i == 0 ? 12 : 16, 16 - edge);
        }
    }

    private static final int LIGHT = 9;
    private static final float BONE_MEAL_CHANCE = 0.45F;

    public TrunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HEIGHT, 0).setValue(THICKNESS, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEIGHT, THICKNESS);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HEIGHT) == 0 ? new TreeBlockEntity(pos, state) : null;
    }

    @Override
    public BlockPos getRoot(BlockGetter level, BlockPos pos, BlockState state) {
        return pos.below(state.getValue(HEIGHT));
    }

    @Nullable
    @Override
    public BlockPos getLimb(BlockPos pos, BlockState state) {
        return null;
    }

    private static boolean isSapling(BlockState state) {
        return state.getValue(THICKNESS) == 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(THICKNESS)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isSapling(state) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    // Soil

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(HEIGHT) > 0 || below.is(BlockTags.DIRT) || below.getBlock() instanceof FarmBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    // Growing

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HEIGHT) == 0;
    }

    /** Light counts above the crown, as it is dark under its own leaves. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TreeBlockEntity tree && level.isAreaLoaded(pos, TreeShape.REACH)
                && level.getRawBrightness(tree.getHeight() == 0 ? pos : pos.above(tree.getHeight() + TreeShape.CROWN + 1), 0) >= LIGHT
                && CommonHooks.canCropGrow(level, pos, state, true)) {
            tree.grow(level, random);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return canBoost(level, pos);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return boostWorks(level, random, pos);
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        boost(level, random, pos);
    }

    /** For any part of a tree. */
    static boolean canBoost(BlockGetter level, BlockPos pos) {
        Found found = TreePart.find(level, pos);
        return found != null && found.tree().canBoost(found.branch());
    }

    static boolean boostWorks(Level level, RandomSource random, BlockPos pos) {
        Found found = TreePart.find(level, pos);
        return found != null && random.nextFloat() < BONE_MEAL_CHANCE / found.tree().countBoosted(found.branch());
    }

    static void boost(ServerLevel level, RandomSource random, BlockPos pos) {
        Found found = TreePart.find(level, pos);
        if (found != null) {
            found.tree().boost(found.branch(), random);
        }
    }

    // Shaking

    private static boolean shake(Level level, BlockPos pos) {
        Found found = TreePart.find(level, pos);
        if (found == null || !found.tree().hasRipe()) {
            return false;
        }
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1, 0.7F);
            found.tree().shake();
        }
        return true;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        shake(level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return shake(level, pos) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    /** Bone meal would otherwise shake it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.is(Items.BONE_MEAL) && canBoost(level, pos)
                ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // Felling

    /** The thicker, the longer it takes. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return isSapling(state) ? 1 : super.getDestroyProgress(state, player, level, pos) / state.getValue(THICKNESS);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Found found = TreePart.find(level, pos);
        if (found != null && player.isCreative()) {
            found.tree().dropNothing();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** However it was broken, the rest comes down with it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this) && level.getBlockEntity(getRoot(level, pos, state)) instanceof TreeBlockEntity tree
                && !tree.isBuilding()) {
            tree.fell(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        Found found = TreePart.find(level, pos);
        return found == null ? new ItemStack(KithPlants.CHESTNUT.get()) : TreeItem.of(found.tree().getKind().getSeed(), found.tree().getSeedStrain(), 1);
    }
}
