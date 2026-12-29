package com.mcmodders.bakersbounty.blocks;

import com.mcmodders.bakersbounty.blockentities.StoneOvenBlockEntity;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * An oven with an open mouth. Bread is put in and taken out by hand, where the player aims (see StoneOvenBlockEntity).
 * Positions inside it are measured from the middle of the block, with the mouth at -z and the fire at +z.
 */
public class StoneOvenBlock extends BaseEntityBlock {

    public static final MapCodec<StoneOvenBlock> CODEC = simpleCodec(StoneOvenBlock::new);
    /** The side the mouth is on. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final int MAX_GLOW = 4;
    /** How brightly the fire lights up the room. */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, MAX_GLOW);

    public static final double FLOOR = 3 / 16.0;
    public static final double CEILING = 12 / 16.0;
    private static final double HALF_WIDTH = 6 / 16.0;
    private static final double BACK = 7 / 16.0;
    private static final int[] LIGHT = {0, 6, 9, 12, 14};

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES.put(facing, Shapes.join(Shapes.block(),
                    box(facing, -HALF_WIDTH, FLOOR, -0.5, HALF_WIDTH, CEILING, BACK), BooleanOp.ONLY_FIRST));
        }
    }

    public StoneOvenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(GLOW, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GLOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    public static int getLight(BlockState state) {
        return LIGHT[state.getValue(GLOW)];
    }

    // --- Where things are ------------------------------------------------------------------------------------------

    /** Turns a position in the world into one inside the oven. */
    public static Vec3 toInside(BlockPos pos, Direction facing, Vec3 location) {
        double x = location.x - pos.getX() - 0.5;
        double z = location.z - pos.getZ() - 0.5;
        double y = location.y - pos.getY();
        return switch (facing) {
            case SOUTH -> new Vec3(-x, y, -z);
            case EAST -> new Vec3(z, y, -x);
            case WEST -> new Vec3(-z, y, x);
            default -> new Vec3(x, y, z);
        };
    }

    /** Turns a position inside the oven into one in its block. */
    public static Vec3 toBlock(Direction facing, double x, double y, double z) {
        return switch (facing) {
            case SOUTH -> new Vec3(0.5 - x, y, 0.5 - z);
            case EAST -> new Vec3(0.5 - z, y, 0.5 + x);
            case WEST -> new Vec3(0.5 + z, y, 0.5 - x);
            default -> new Vec3(0.5 + x, y, 0.5 + z);
        };
    }

    /** A box inside the oven. */
    public static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        Vec3 a = toBlock(facing, x0, y0, z0);
        Vec3 b = toBlock(facing, x1, y1, z1);
        return Shapes.box(Math.min(a.x, b.x), y0, Math.min(a.z, b.z), Math.max(a.x, b.x), y1, Math.max(a.z, b.z));
    }

    /** Whether this hit is on the front or something in the oven, and not on its other sides. */
    public static boolean isInside(BlockState state, BlockHitResult hit) {
        Direction facing = state.getValue(FACING);
        Vec3 inside = toInside(hit.getBlockPos(), facing, hit.getLocation());
        return hit.getDirection() == facing
                || Math.abs(inside.x) < HALF_WIDTH + 0.01 && inside.y < CEILING + 0.01 && inside.y > FLOOR - 0.01 && inside.z < BACK + 0.01;
    }

    // Hollow, so that what is inside can be aimed at
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape oven = SHAPES.get(state.getValue(FACING));
        return level.getBlockEntity(pos) instanceof StoneOvenBlockEntity entity ? entity.getOutline(oven) : oven;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // --- Using it --------------------------------------------------------------------------------------------------

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return isInside(state, hit) && player.mayBuild() && level.getBlockEntity(pos) instanceof StoneOvenBlockEntity oven
                ? oven.useItem(player, hand, stack, hit.getLocation())
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return isInside(state, hit) && player.mayBuild() && level.getBlockEntity(pos) instanceof StoneOvenBlockEntity oven
                ? oven.useHands(player, hit.getLocation())
                : InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StoneOvenBlockEntity oven) {
            oven.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoneOvenBlockEntity(pos, state);
    }

    /** Runs on both sides, so that the bread browns smoothly without a stream of updates. */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.STONE_OVEN.get(), (at, pos, current, oven) -> oven.tick());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof StoneOvenBlockEntity oven)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        if (oven.isLit()) {
            if (random.nextInt(10) == 0) {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE,
                        SoundSource.BLOCKS, 0.5F + random.nextFloat() * 0.5F, random.nextFloat() * 0.7F + 0.6F, false);
            }
            if (random.nextInt(3) == 0) {
                // Out of the top, so it doesn't hide the bread
                particle(level, pos, facing, ParticleTypes.SMOKE, random.triangle(0, 0.2), 1.02, random.triangle(0.15, 0.15));
            }
        }
        for (int spot = 0; spot < StoneOvenBlockEntity.SPOTS; spot++) {
            if (oven.isSteaming(spot) && random.nextInt(8) == 0) {
                particle(level, pos, facing, ParticleTypes.WHITE_SMOKE, oven.getSpotX(spot) + random.triangle(0, 0.08), 0.45,
                        oven.getSpotZ(spot) + random.triangle(0, 0.08));
            }
        }
    }

    private static void particle(Level level, BlockPos pos, Direction facing, ParticleOptions particle,
                                 double x, double y, double z) {
        Vec3 at = toBlock(facing, x, y, z).add(pos.getX(), pos.getY(), pos.getZ());
        level.addParticle(particle, at.x, at.y, at.z, facing.getStepX() * 0.01, 0.01, facing.getStepZ() * 0.01);
    }
}
