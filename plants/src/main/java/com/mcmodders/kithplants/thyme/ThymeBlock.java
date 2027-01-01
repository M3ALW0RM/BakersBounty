package com.mcmodders.kithplants.thyme;

import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A thyme bush, wild or planted, that is trimmed over and over and never replanted. It needs no farmland or water and
 * does as well anywhere. The {@link ThymeBlockEntity} has everything about it, and {@link ThymeSide} is what one side does.
 */
public class ThymeBlock extends BushBlock implements EntityBlock, BonemealableBlock {

    public static final MapCodec<ThymeBlock> CODEC = simpleCodec(ThymeBlock::new);

    /** The harvest in the loot table, because it depends on the bush. */
    public static final ResourceLocation HARVEST = KithPlants.id("harvest");

    // For each side and random tick, which comes about once in 68 seconds. That makes 10 minutes for a step, and an hour
    // of standing untouched for each of the two stages of turning woody
    private static final float GROWTH_CHANCE = 1 / 9F;
    private static final float AGE_CHANCE = 1 / 13F;
    /** For a side that reaches its full length. */
    private static final float ODD_CHANCE = 1 / 25F;
    private static final int LIGHT = 9;

    /** Before the sprigs that were just cut can be planted, which would happen by itself while use is held. */
    private static final int HARVEST_DELAY = 20;

    public ThymeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThymeBlockEntity(pos, state);
    }

    @Nullable
    private static ThymeBlockEntity getBush(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ThymeBlockEntity bush ? bush : null;
    }

    // How big it gets

    public int getLongest() {
        return ThymeSide.LONGEST;
    }

    int getMostBushy() {
        return ThymeSide.MOST_BUSHY;
    }

    public float getScale() {
        return 1;
    }

    /** Where it stands within the block, in pixels. */
    public float getSoilHeight() {
        return 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        ThymeBlockEntity bush = getBush(level, pos);
        VoxelShape shape = Shapes.empty();
        for (int side = 0; bush != null && side < 4; side++) {
            shape = Shapes.or(shape, Shapes.create(bush.getBox(side)));
        }
        return shape;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Tags.Blocks.GRAVELS) || state.getBlock() instanceof FarmBlock;
    }

    // Growing

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ThymeBlockEntity bush = getBush(level, pos);
        if (bush != null && level.isAreaLoaded(pos, 1) && level.getRawBrightness(pos, 0) >= LIGHT && CommonHooks.canCropGrow(level, pos, state, true)) {
            bush.grow(random, GROWTH_CHANCE, AGE_CHANCE, ODD_CHANCE);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        ThymeBlockEntity bush = getBush(level, pos);
        return bush != null && !bush.isGrown();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    /** It never brings an odd branch, or nobody would wait and watch for one. */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        ThymeBlockEntity bush = getBush(level, pos);
        if (bush != null) {
            bush.grow(random, 1, 0, 0);
        }
    }

    // Trimming

    /** Crouching with something in hand would use that instead, such as the sprigs from the last trim. */
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isSecondaryUseActive() && !event.getItemStack().is(Items.BONE_MEAL)
                && getBush(event.getLevel(), event.getPos()) instanceof ThymeBlockEntity bush
                && (bush.canCutBack() || bush.isHeld(bush.getAimed(event.getHitVec().getLocation())))) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    /** Bone meal would otherwise trim it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.is(Items.BONE_MEAL) && isValidBonemealTarget(level, pos, state)
                ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** A click trims the side that the player aims at. Holding use goes on to the next side, and crouching cuts back all of them. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ThymeBlockEntity bush = getBush(level, pos);
        if (bush == null) {
            return InteractionResult.PASS;
        }
        int side = bush.getAimed(hit.getLocation());
        boolean crouching = player.isSecondaryUseActive();
        if (bush.isHeld(side)) {
            return InteractionResult.CONSUME;
        }
        if (crouching ? !bush.canCutBack() : !bush.get(side).canTrim()) {
            return InteractionResult.PASS;
        }
        List<ItemStack> sprigs = crouching ? bush.cutBack() : bush.trim(side);
        if (!level.isClientSide) {
            sprigs.forEach(stack -> popResource(level, pos, stack));
            player.getCooldowns().addCooldown(KithPlants.THYME_SPRIG.get(), HARVEST_DELAY);
            level.playSound(null, pos, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1, (crouching ? 0.7F : 1) + level.random.nextFloat() * 0.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ThymeBlockEntity bush)) {
            return List.of();
        }
        return super.getDrops(state, params.withDynamicDrop(HARVEST, output -> bush.getDrops().forEach(output)));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ThymeBlockEntity bush = getBush(level, pos);
        return bush == null ? super.getCloneItemStack(state, target, level, pos, player) : ThymeSprigItem.of(bush.getStrain(), 1);
    }

    /** In a flower pot, where it stays small. */
    public static class Potted extends ThymeBlock {

        public static final MapCodec<Potted> CODEC = simpleCodec(Potted::new);

        private static final VoxelShape POT = box(5, 0, 5, 11, 6, 11);

        public Potted(Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<? extends BushBlock> codec() {
            return CODEC;
        }

        @Override
        public int getLongest() {
            return ThymeSide.LONGEST - 1;
        }

        @Override
        int getMostBushy() {
            return ThymeSide.MOST_BUSHY - 1;
        }

        @Override
        public float getScale() {
            return 0.75F;
        }

        @Override
        public float getSoilHeight() {
            return 4;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.or(POT, super.getShape(state, level, pos, context));
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return POT;
        }

        /** As any flower pot, even in the air. */
        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return true;
        }
    }
}
