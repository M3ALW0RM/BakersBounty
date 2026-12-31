package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * One to three garlic plants in a block, wild or planted. Each is planted, grows, and is pulled up by itself, bulb and all.
 * The {@link GarlicBlockEntity} has everything about them, and {@link GarlicPlant} is what one of them does.
 */
public class GarlicBlock extends BushBlock implements EntityBlock, BonemealableBlock {

    public static final MapCodec<GarlicBlock> CODEC = simpleCodec(GarlicBlock::new);

    /** The harvest in the loot table, because it depends on the plants. */
    public static final ResourceLocation HARVEST = KithPlants.id("harvest");

    /** From forests and meadows, neither hot nor cold, and wet. */
    public static final Strain WILD = new Strain(new Climate(2, 2), Looks.WILD);

    // For each random tick. Rows don't matter to garlic as they do to wheat, only what shares its block
    private static final float GROWTH_CHANCE = 1 / 4F;
    private static final float POOR_SOIL_GROWTH_CHANCE = 1 / 9F;
    private static final int LIGHT = 9;

    /** Before what was just harvested can be used, which would happen by itself while use is held. */
    private static final int HARVEST_DELAY = 20;

    public GarlicBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GarlicBlockEntity(pos, state);
    }

    @Nullable
    private static GarlicBlockEntity getBed(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GarlicBlockEntity bed ? bed : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        GarlicBlockEntity bed = getBed(level, pos);
        VoxelShape shape = Shapes.empty();
        for (int spot = 0; bed != null && spot < GarlicBlockEntity.SPOTS; spot++) {
            if (bed.get(spot) != null) {
                shape = Shapes.or(shape, Shapes.create(bed.getBox(spot)));
            }
        }
        return shape.isEmpty() ? Block.box(2, 0, 2, 14, 8, 14) : shape;
    }

    /** So that another clove goes next to those that are there. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        GarlicBlockEntity bed = getBed(context.getLevel(), context.getClickedPos());
        return context.getItemInHand().getItem() instanceof GarlicPlantingItem && bed != null && bed.hasRoom();
    }

    // Growing

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        GarlicBlockEntity bed = getBed(level, pos);
        if (bed == null || !level.isAreaLoaded(pos, 1) || level.getRawBrightness(pos, 0) < LIGHT) {
            return;
        }
        boolean fertile = level.getBlockState(pos.below()).isFertile(level, pos.below());
        for (int spot = 0; spot < GarlicBlockEntity.SPOTS; spot++) {
            GarlicPlant plant = bed.get(spot);
            if (plant != null && CommonHooks.canCropGrow(level, pos, state,
                    random.nextFloat() * plant.growingTime() < (fertile ? GROWTH_CHANCE : POOR_SOIL_GROWTH_CHANCE))) {
                bed.grow(spot, random);
                CommonHooks.fireCropGrowPost(level, pos, state);
            }
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        GarlicBlockEntity bed = getBed(level, pos);
        for (int spot = 0; bed != null && spot < GarlicBlockEntity.SPOTS; spot++) {
            if (bed.get(spot) != null && !bed.get(spot).isFinished()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    /** One step for each plant. While any bulb is still growing, those that are ripe don't go on to flower. It never makes one die back. */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        GarlicBlockEntity bed = getBed(level, pos);
        if (bed == null) {
            return;
        }
        boolean unripe = false;
        for (int spot = 0; spot < GarlicBlockEntity.SPOTS; spot++) {
            unripe |= bed.get(spot) != null && !bed.get(spot).isRipe();
        }
        for (int spot = 0; spot < GarlicBlockEntity.SPOTS; spot++) {
            GarlicPlant plant = bed.get(spot);
            if (plant != null && !plant.isFinished() && !(unripe && plant.isRipe())) {
                bed.grow(spot, random);
            }
        }
    }

    // Cutting scapes and pulling up

    /** Crouching, as with green chilies, so that nobody gives up the flowers by accident. */
    private static boolean canCut(GarlicPlant plant, Player player) {
        return plant.canCut() && player.isSecondaryUseActive();
    }

    /** Crouching with something in hand would use that instead, and the first scape lands in the hand. */
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        GarlicBlockEntity bed = event.getItemStack().is(Items.BONE_MEAL) ? null : getBed(event.getLevel(), event.getPos());
        int spot = bed == null ? -1 : bed.getAimed(event.getHitVec().getLocation());
        if (spot >= 0 && canCut(bed.get(spot), event.getEntity())) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    /** Bone meal would otherwise pull up a ripe plant instead of making it flower. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.is(Items.BONE_MEAL) && isValidBonemealTarget(level, pos, state)
                ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** It takes a few tugs. Holding use keeps tugging, and goes on to whatever the player aims at next. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GarlicBlockEntity bed = getBed(level, pos);
        int spot = bed == null ? -1 : bed.getAimed(hit.getLocation());
        if (spot >= 0 && canCut(bed.get(spot), player)) {
            if (!level.isClientSide) {
                bed.set(spot, bed.get(spot).withoutScape());
                popResource(level, pos, new ItemStack(KithPlants.GARLIC_SCAPE.get()));
                player.getCooldowns().addCooldown(KithPlants.GARLIC_SCAPE.get(), HARVEST_DELAY);
                level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.9F + level.random.nextFloat() * 0.3F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // Otherwise holding use to cut would go on and pull the plant up
        if (spot < 0 || !bed.get(spot).isRipe() || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            GarlicPlant plant = bed.get(spot);
            boolean out = plant.comesOut();
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.below())),
                    pos.getX() + GarlicBlockEntity.centerX(spot), pos.getY() + 0.05, pos.getZ() + GarlicBlockEntity.centerZ(spot),
                    out ? 12 : 4, 0.08, 0.02, 0.08, 0.05);
            level.playSound(null, pos, out ? SoundEvents.CROP_BREAK : SoundEvents.ROOTED_DIRT_HIT, SoundSource.BLOCKS,
                    0.8F, 0.8F + 0.15F * plant.tugs() + level.random.nextFloat() * 0.1F);
            if (out) {
                take(level, pos, bed, spot, true);
                player.getCooldowns().addCooldown(KithPlants.GARLIC_SEEDS.get(), HARVEST_DELAY);
                player.getCooldowns().addCooldown(KithPlants.GARLIC_SCAPE.get(), HARVEST_DELAY);
            } else {
                bed.set(spot, plant.tug());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Leaves the others standing. */
    private static void take(Level level, BlockPos pos, GarlicBlockEntity bed, int spot, boolean drop) {
        List<ItemStack> drops = bed.get(spot).getDrops(bed.getClimate());
        if (bed.count() == 1) {
            level.removeBlock(pos, false);
        } else {
            bed.set(spot, null);
        }
        if (drop) {
            drops.forEach(stack -> popResource(level, pos, stack));
        }
    }

    /** Digging takes only the plant that the player looks at. Anything else that breaks the block takes them all. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        GarlicBlockEntity bed = getBed(level, pos);
        if (bed == null || bed.count() < 2 || !(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS || !hit.getBlockPos().equals(pos)) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        // The server says what is left
        if (!level.isClientSide) {
            take(level, pos, bed, bed.getAimed(hit.getLocation()), willHarvest);
        }
        return false;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof GarlicBlockEntity bed)) {
            return List.of();
        }
        return super.getDrops(state, params.withDynamicDrop(HARVEST, output -> bed.getDrops().forEach(output)));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        GarlicBlockEntity bed = getBed(level, pos);
        int spot = bed == null ? -1 : bed.getAimed(target.getLocation());
        return spot < 0 ? super.getCloneItemStack(state, target, level, pos, player) : bed.get(spot).getMain(bed.getClimate());
    }
}
