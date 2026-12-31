package com.mcmodders.foodways.stew;

import com.mcmodders.foodways.Foodways;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft's cauldron sitting on Minecraft's campfire, low enough to look into. It has no item: using a cauldron on a
 * campfire makes it (see {@link Stewing}), and it comes apart into the two again. Being a campfire, it can be lit, put
 * out and have a meal around it like one. It doesn't smoke, so that the stew can be seen.
 */
public class StewPotBlock extends CampfireBlock {

    // For the parent's type, which is what codec() has to return
    public static final MapCodec<CampfireBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("campfire").forGetter(block -> ((StewPotBlock) block).campfire),
            propertiesCodec()
    ).apply(instance, StewPotBlock::new));

    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 7, 16), Block.box(1, 7, 1, 15, 16, 15));

    private final Block campfire;

    /** @param campfire the one it stands on */
    public StewPotBlock(Block campfire, Properties properties) {
        // The sparks would fly through the pot
        super(false, campfire == Blocks.SOUL_CAMPFIRE ? 2 : 1, properties);
        this.campfire = campfire;
    }

    @Override
    public MapCodec<CampfireBlock> codec() {
        return CODEC;
    }

    /** The same fire without the cauldron. */
    public BlockState getCampfire(BlockState state) {
        return campfire.withPropertiesOf(state);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StewPotBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Foodways.STEW_POT_ENTITY.get(), (l, p, s, pot) -> pot.tick());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof StewPotBlockEntity pot && pot.use(player, hand, stack)
                ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Stirs, or takes the cauldron off the fire when crouching. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !(level.getBlockEntity(pos) instanceof StewPotBlockEntity pot)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (!player.isSecondaryUseActive()) {
                pot.stir();
            } else if (pot.canLift()) {
                level.setBlockAndUpdate(pos, getCampfire(state));
                player.getInventory().placeItemBackInInventory(new ItemStack(Blocks.CAULDRON));
                level.playSound(null, pos, SoundEvents.LANTERN_BREAK, SoundSource.BLOCKS, 1, 0.7F);
            } else {
                player.displayClientMessage(Component.translatable("message.foodways.stew.no_lifting"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sends a stir to the players nearby. */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        super.triggerEvent(state, level, pos, id, param);
        return level.getBlockEntity(pos) instanceof StewPotBlockEntity pot && pot.triggerEvent(id, param);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(getCampfire(state).getDrops(params));
        drops.add(new ItemStack(Blocks.CAULDRON));
        return drops;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StewPotBlockEntity pot) {
            pot.dropRaw();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** The cauldron is in the way of the fire. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity.getY() < pos.getY() + 0.9) {
            super.entityInside(state, level, pos, entity);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (!state.getValue(LIT) || !(level.getBlockEntity(pos) instanceof StewPotBlockEntity pot) || pot.getWater() == 0) {
            return;
        }
        double y = pos.getY() + pot.getSurface() + 0.02;
        // They are the color of water. The renderer draws the ones in stew
        for (int i = 0; i < 2 && pot.getStirs() == 0; i++) {
            level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.2 + random.nextDouble() * 0.6, y,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.01, 0);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, y + 0.1,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
        }
        if (random.nextInt(pot.isStirred() && !pot.isReady() ? 3 : 8) == 0) {
            level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.5F, 0.6F + random.nextFloat() * 0.3F, false);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The same as for a cauldron with that much water. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StewPotBlockEntity pot
                ? Math.ceilDiv(pot.getBowls(), StewPotBlockEntity.BOWLS_PER_WATER) : 0;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(Blocks.CAULDRON);
    }
}
