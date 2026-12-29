package com.mcmodders.bakersbounty.blockentities;

import com.mcmodders.bakersbounty.dough.Starter;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.StarterItem;
import com.mcmodders.bakersbounty.items.WaterBowlItem;
import com.mcmodders.bakersbounty.registry.ModBlockEntities;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.playtest.PlaytestLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** The bowl standing on a block. Flour turns water into a starter, and feeds a starter later on. */
public class StarterBlockEntity extends BlockEntity {

    /** Keeps holding use from picking up what was only just set down, or setting it down again. It repeats faster than this. */
    static final int HELD_DELAY = 6;
    private static final int HAND_COOLDOWN = 10;

    /** How much water was already used from the bowl, as item damage. */
    private int waterUsed;
    @Nullable
    private Starter starter;
    private final SlowClock clock = new SlowClock();
    private long lastUse;

    public StarterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STARTER.get(), pos, state);
    }

    /** Null if it is still plain water. */
    @Nullable
    public Starter getStarter() {
        return starter;
    }

    /** How full of water it is, from 0 to 1. */
    public float getWater() {
        return 1 - (float) waterUsed / WaterBowlItem.USES;
    }

    /** How much it bubbles, from 0 to 1. */
    public float getLiveliness() {
        if (starter == null) {
            return 0;
        }
        return switch (starter.getStage()) {
            case MIXED, QUIET -> 0;
            case FIRST_BUBBLES -> Mth.lerp(2F * starter.catching() / Starter.DAY, 0.7F, 0.1F);
            case HUNGRY -> 0.4F;
            case FULL -> 0.8F;
            case GROWING -> 1;
        };
    }

    public ItemStack getItem() {
        ItemStack bowl = new ItemStack(starter == null ? ModItems.WATER_BOWL.get() : ModItems.STARTER.get());
        if (starter == null) {
            bowl.setDamageValue(waterUsed);
        } else {
            bowl.set(ModDataComponents.STARTER.get(), starter);
        }
        return bowl;
    }

    /** Called right after placing the block. */
    public void setDown(ItemStack bowl) {
        starter = bowl.getItem() instanceof StarterItem ? StarterItem.get(bowl) : null;
        waterUsed = starter == null ? bowl.getDamageValue() : 0;
        clock.start(level);
        lastUse = level.getGameTime();
        play(SoundEvents.WOOD_PLACE, 0.6F, 1.3F);
        PlaytestLog.record(level, null, worldPosition, "bowl_set_down", getItem(), "");
        sync();
    }

    /** The same on both sides. The server tells the client when something changes. */
    public void tick() {
        if (starter == null) {
            return;
        }
        int ticks = clock.advance(level);
        Starter before = starter;
        starter = before.after(ticks);
        if (!level.isClientSide) {
            if (before.getStage() != starter.getStage()) {
                PlaytestLog.record(level, null, worldPosition, "starter_changed", starter.getStage(), "");
            }
            if (before.getStage() != starter.getStage() || ticks > 1) {
                if (before.catching() > 0 && starter.catching() == 0) {
                    play(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.3F, 1.2F);
                }
                sync();
            } else if (level.getGameTime() % 20 == 0) {
                setChanged();
            }
        }
    }

    public ItemInteractionResult useItem(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof FlourItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            if (starter == null || starter.canFeed()) {
                if (starter == null) {
                    clock.start(level);
                }
                starter = starter == null ? Starter.MIXED : starter.feed();
                PlaytestLog.record(level, player, worldPosition, "starter_flour", stack.copyWithCount(1), starter.getStage());
                if (level instanceof ServerLevel server) {
                    server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)),
                            worldPosition.getX() + 0.5, worldPosition.getY() + 0.25, worldPosition.getZ() + 0.5, 6, 0.08, 0.05, 0.08, 0.02);
                }
                stack.consume(1, player);
                play(SoundEvents.SAND_PLACE, 0.5F, 1.4F);
                sync();
            }
            player.displayClientMessage(describe(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What is in it and what comes of it. */
    public Component describe() {
        return starter == null ? Component.translatable("starter.bakersbounty.water") : starter.describe();
    }

    public InteractionResult pickUp(Player player) {
        if (!level.isClientSide) {
            long now = level.getGameTime();
            boolean held = now - lastUse < HELD_DELAY;
            lastUse = now;
            if (!held) {
                ItemStack bowl = getItem();
                PlaytestLog.record(level, player, worldPosition, "bowl_pick_up", bowl, "");
                level.removeBlockEntity(worldPosition);
                level.removeBlock(worldPosition, false);
                play(SoundEvents.ITEM_PICKUP, 0.3F, 1.2F);
                player.setItemInHand(InteractionHand.MAIN_HAND, bowl);
                pauseUse(player, bowl);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Gives the player time to let go of use before it sets down what they just picked up. */
    static void pauseUse(Player player, ItemStack stack) {
        player.getCooldowns().addCooldown(stack.getItem(), HAND_COOLDOWN);
    }

    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5, getItem());
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("WaterUsed", waterUsed);
        if (starter != null) {
            Starter.CODEC.encodeStart(NbtOps.INSTANCE, starter).ifSuccess(saved -> tag.put("Starter", saved));
        }
        clock.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        waterUsed = Math.clamp(tag.getInt("WaterUsed"), 0, WaterBowlItem.USES - 1);
        starter = tag.contains("Starter") ? Starter.CODEC.parse(NbtOps.INSTANCE, tag.get("Starter")).result().orElse(Starter.MIXED) : null;
        clock.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
