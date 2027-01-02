package com.mcmodders.foodways.feast;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

/** Whoever uses it signs it with their own name. */
public class BlankInvitationItem extends Item {

    public BlankInvitationItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack blank = player.getItemInHand(hand);
        level.playSound(player, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.8F, 1);
        return InteractionResultHolder.sidedSuccess(
                ItemUtils.createFilledResult(blank, player, InvitationItem.of(Invited.of(player)), false), level.isClientSide);
    }
}
