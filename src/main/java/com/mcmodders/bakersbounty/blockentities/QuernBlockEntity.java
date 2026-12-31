package com.mcmodders.bakersbounty.blockentities;

import com.mcmodders.bakersbounty.blocks.QuernBlock;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.recipes.QuernRecipe;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Weight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Holds a handful of one kind of seed. The same few turns grind them all, however many there are. */
public class QuernBlockEntity extends BlockEntity {
    /** Enough flour to heap a full pile of dough. */
    public static final int CAPACITY = 12;
    /** How long the stone takes to go around once. It can't be turned again before that. */
    public static final int TURN_TICKS = 8;

    private ItemStack inputItem = ItemStack.EMPTY;
    private int grindingProgress = 0;
    private int maxGrindingProgress = 3;
    private boolean hasMillstone = true; // placeholder until millstone install system is implemented
    private long lastGrindGameTime = -1;

    public QuernBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.QUERN.get(), pos, blockState);
    }

    /** Whether any of these seeds fit: only with the same kind, and only before the first turn. */
    public boolean canAcceptItem(ItemStack item) {
        if (item.isEmpty() || level == null) {
            return false;
        }
        if (!inputItem.isEmpty()) {
            return grindingProgress == 0 && inputItem.getCount() < CAPACITY && ItemStack.isSameItemSameComponents(inputItem, item);
        }
        return level.getRecipeManager()
                .getRecipeFor(QuernRecipe.Type.INSTANCE, new SingleRecipeInput(item), level).isPresent();
    }

    /** Puts in as many of these seeds as fit, and returns how many that was. The stack itself is left alone. */
    public int insertItem(ItemStack item) {
        if (!canAcceptItem(item)) {
            return 0;
        }
        int added = Math.min(item.getCount(), CAPACITY - inputItem.getCount());
        inputItem = item.copyWithCount(inputItem.getCount() + added);
        grindingProgress = 0;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        return added;
    }

    /** From 0 to 1 while the stone goes around, and 1 when it lies still. */
    public float getTurn(float partialTick) {
        if (level == null || lastGrindGameTime < 0) {
            return 1;
        }
        float ticks = level.getGameTime() - lastGrindGameTime + partialTick;
        return ticks < 0 || ticks >= TURN_TICKS ? 1 : ticks / TURN_TICKS;
    }

    /** How many seeds are left to see in the stone. They sink while it turns. */
    public float getSeedsLeft(float partialTick) {
        float turns = grindingProgress == 0 ? 0 : grindingProgress - 1 + getTurn(partialTick);
        return inputItem.getCount() * Math.max(0, 1 - turns / maxGrindingProgress);
    }

    public void grind() {
        if (!inputItem.isEmpty() && getTurn(0) >= 1) {
            if (level != null) lastGrindGameTime = level.getGameTime();
            grindingProgress++;

            if (grindingProgress >= maxGrindingProgress) {
                // Complete the grinding process
                if (level != null) {
                    SingleRecipeInput recipeInput = new SingleRecipeInput(inputItem);
                    Optional<RecipeHolder<QuernRecipe>> recipeHolder = level.getRecipeManager()
                            .getRecipeFor(QuernRecipe.Type.INSTANCE, recipeInput, level);

                    if (recipeHolder.isPresent()) {
                        QuernRecipe recipe = recipeHolder.get().value();
                        ItemStack result = recipe.getResultItem(level.registryAccess()).copy();
                        result.setCount(result.getCount() * inputItem.getCount() * getFlourPerItem(result));
                        // Auto-eject the flour to the world
                        if (!level.isClientSide) {
                            // Calculate spawn position (slightly above the quern)
                            Direction facing = getBlockState().getValue(QuernBlock.FACING);
                            Vec3 vector = Vec3.atBottomCenterOf(worldPosition);
                            double distance = 0.5;
                            vector = vector.add(facing.getNormal().getX()*distance, facing.getNormal().getY()*distance, facing.getNormal().getZ()*distance);
                            double x = vector.x();
                            double y = vector.y();
                            double z = vector.z();

                            // Create and spawn the item entity
                            net.minecraft.world.entity.item.ItemEntity itemEntity =
                                    new net.minecraft.world.entity.item.ItemEntity(level, x, y, z, result);
                            itemEntity.setDeltaMovement(0, 0.1, 0); // Small upward velocity
                            level.addFreshEntity(itemEntity);

                            // Optional: Play sound effect
                            level.playSound(null, worldPosition,
                                    net.minecraft.sounds.SoundEvents.GRINDSTONE_USE,
                                    net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1.0f);
                        }

                        inputItem = ItemStack.EMPTY;
                        grindingProgress = 0;
                    }
                }
            }

            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /** What is weighed gives as much as it weighs. Seeds aren't, and give one each. */
    private int getFlourPerItem(ItemStack flour) {
        Integer grams = inputItem.get(Foodways.WEIGHT);
        return grams == null ? 1 : Math.max(1, grams / Math.max(Weight.STEP, Weight.of(flour)));
    }

    public boolean hasInputItem() {
        return !inputItem.isEmpty();
    }

    public ItemStack getInputItem() {
        return inputItem;
    }

    public int getGrindingProgress() {
        return grindingProgress;
    }

    public int getMaxGrindingProgress() {
        return maxGrindingProgress;
    }

    public boolean hasMillstone() {
        return hasMillstone;
    }

    public boolean isGrinding() {
        return !inputItem.isEmpty() && grindingProgress > 0;
    }

    public void drops() {
        SimpleContainer inventory = new SimpleContainer(1);
        inventory.setItem(0, inputItem);

        if (level != null) {
            Containers.dropContents(level, worldPosition, inventory);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("InputItem", inputItem.saveOptional(registries));
        tag.putInt("GrindingProgress", grindingProgress);
        tag.putBoolean("HasMillstone", hasMillstone);
        tag.putLong("LastGrindGameTime", lastGrindGameTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inputItem = ItemStack.parseOptional(registries, tag.getCompound("InputItem"));
        grindingProgress = tag.getInt("GrindingProgress");
        if (tag.contains("HasMillstone")) hasMillstone = tag.getBoolean("HasMillstone");
        if (tag.contains("LastGrindGameTime")) lastGrindGameTime = tag.getLong("LastGrindGameTime");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}