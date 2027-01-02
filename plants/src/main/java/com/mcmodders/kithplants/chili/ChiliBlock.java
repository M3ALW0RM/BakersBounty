package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A chili plant, wild or planted. The better it suits the climate, the taller and fuller it grows, the more it
 * bears, the redder its chilies and the more often it can be picked. Picking leaves it standing until it withers after
 * its last harvest. Its ripe chilies have the seeds for the next generation. {@link ChiliShape} says how it is put together.
 */
public class ChiliBlock extends CropBlock implements EntityBlock {

    public static final MapCodec<ChiliBlock> CODEC = simpleCodec(ChiliBlock::new);

    public static final IntegerProperty AGE = BlockStateProperties.AGE_7;
    public static final EnumProperty<ChiliPart> PART = EnumProperty.create("part", ChiliPart.class);

    /** When it shows what it turned out to be. See {@link ChiliBlockEntity#getSeedStrain} for why digging it up then gains nothing. */
    static final int TELLING = 2;
    /** Buds first, then two sizes of chili that point up, and when they are ripe they hang down. */
    public static final int BUDDING = 4;
    public static final int RIPE = 7;
    /** The last stage before that, when chilies can be picked green. */
    public static final int GREEN = RIPE - 1;

    /** The chilies and the seed in the loot table, because their number and strain depend on the plant. */
    public static final ResourceLocation HARVEST = KithPlants.id("harvest");
    /** In one chili. Even the worst plant gives a chili, so there is always enough to try again. */
    public static final int SEEDS_IN_CHILI = 4;

    /** From the savanna. */
    public static final Strain WILD = new Strain(new Climate(Climate.MAX_WARMTH, 0), Looks.WILD);

    public ChiliBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, ChiliPart.SHORT));
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, PART);
    }

    @Override
    protected IntegerProperty getAgeProperty() {
        return AGE;
    }

    @Override
    public int getMaxAge() {
        return RIPE;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return KithPlants.CHILI_SEEDS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ChiliPart.UPPER ? null : new ChiliBlockEntity(pos, state);
    }

    /** The plant that this block is part of, or null while it is only half there. */
    @Nullable
    private static ChiliBlockEntity getPlant(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(getRoot(pos, state)) instanceof ChiliBlockEntity plant ? plant : null;
    }

    public static BlockPos getRoot(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ChiliPart.UPPER ? pos.below() : pos;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        ChiliBlockEntity plant = getPlant(level, pos, state);
        int height = plant == null || !plant.hasLevel() ? 16 : plant.getShape().height();
        int bottom = state.getValue(PART) == ChiliPart.UPPER ? 16 : 0;
        return Block.box(2, 0, 2, 14, Math.clamp(height - bottom, 1, 16), 14);
    }

    // Soil and neighbors

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(BlockTags.DIRT);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(PART) == ChiliPart.UPPER
                ? isPart(level.getBlockState(pos.below()), ChiliPart.LOWER) : super.canSurvive(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP && state.getValue(PART) == ChiliPart.LOWER && !isPart(neighbor, ChiliPart.UPPER)) {
            state = state.setValue(PART, ChiliPart.SHORT);
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    private boolean isPart(BlockState state, ChiliPart part) {
        return state.is(this) && state.getValue(PART) == part;
    }

    // Growing

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) != ChiliPart.UPPER && super.isRandomlyTicking(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Bigger chilies take longer to fill out
        if (getAge(state) >= BUDDING && level.getBlockEntity(pos) instanceof ChiliBlockEntity plant
                && random.nextFloat() * ChiliLooks.fillingTime(plant.getStrain().looks()) >= 1) {
            return;
        }
        if (level.isAreaLoaded(pos, 1) && level.getRawBrightness(pos, 0) >= 9 && !isMaxAge(state)
                && CommonHooks.canCropGrow(level, pos, state, random.nextInt((int) (25 / getGrowthSpeed(state, level, pos)) + 1) == 0)) {
            growCrops(level, pos, state);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    /** One step, by itself or with bone meal. */
    @Override
    public void growCrops(Level level, BlockPos pos, BlockState state) {
        BlockPos root = getRoot(pos, state);
        BlockState lower = level.getBlockState(root);
        if (!lower.is(this) || isMaxAge(lower) || !(level.getBlockEntity(root) instanceof ChiliBlockEntity plant)) {
            return;
        }
        int age = getAge(lower) + 1;
        if (age == TELLING) {
            plant.vary(level.random);
        } else if (age == RIPE) {
            plant.ripen();
        }
        if (age <= BUDDING) {
            plant.lookForBeans();
        }
        setAge(level, root, lower, age, plant);
    }

    private void setAge(Level level, BlockPos root, BlockState lower, int age, ChiliBlockEntity plant) {
        BlockPos above = root.above();
        boolean tall = isPart(level.getBlockState(above), ChiliPart.UPPER)
                || ChiliShape.wantsSecondBlock(age, plant.getStepsOff()) && level.isEmptyBlock(above) && !level.isOutsideBuildHeight(above);
        level.setBlock(root, lower.setValue(AGE, age).setValue(PART, tall ? ChiliPart.LOWER : ChiliPart.SHORT), Block.UPDATE_CLIENTS);
        if (tall) {
            level.setBlock(above, defaultBlockState().setValue(AGE, age).setValue(PART, ChiliPart.UPPER), Block.UPDATE_CLIENTS);
        }
    }

    // Harvest

    /** Crouching picks green ones, so that nobody does it by accident. */
    private static boolean canPick(BlockState state, Player player) {
        return state.getValue(AGE) == RIPE || state.getValue(AGE) == GREEN && player.isSecondaryUseActive();
    }

    /** Crouching with something in hand would use that instead, and the first chilies picked land in the hand. */
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (state.is(KithPlants.CHILI_PLANT) && canPick(state, event.getEntity()) && !event.getItemStack().is(Items.BONE_MEAL)) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ChiliBlockEntity plant = getPlant(level, pos, state);
        if (!canPick(state, player) || plant == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            popResource(level, pos, getChilies(plant, state.getValue(AGE) == GREEN));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
            if (plant.pick()) {
                setAge(level, plant.getBlockPos(), plant.getBlockState(), BUDDING, plant);
            } else {
                level.destroyBlock(plant.getBlockPos(), false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** They keep only what they pass on, so that all chilies of a strain stack, wherever they grew. */
    private static ItemStack getChilies(ChiliBlockEntity plant, boolean green) {
        return ChiliItem.of(plant.getStrain(), green, plant.getShape().chilies());
    }

    private static ItemStack getSeed(ChiliBlockEntity plant) {
        ItemStack seeds = new ItemStack(KithPlants.CHILI_SEEDS.get());
        seeds.set(Foodways.STRAIN, plant.getSeedStrain());
        return seeds;
    }

    /** The whole plant drops from its lower block. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (state.getValue(PART) == ChiliPart.UPPER || !(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ChiliBlockEntity plant)) {
            return List.of();
        }
        boolean ripe = isMaxAge(state);
        return super.getDrops(state, params.withDynamicDrop(HARVEST, output -> {
            if (ripe) {
                output.accept(getChilies(plant, false));
            }
            output.accept(getSeed(plant));
        }));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) == ChiliPart.UPPER && isPart(level.getBlockState(pos.below()), ChiliPart.LOWER)) {
            level.destroyBlock(pos.below(), !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ChiliBlockEntity plant = getPlant(level, pos, state);
        return plant == null ? super.getCloneItemStack(level, pos, state) : getSeed(plant);
    }
}
