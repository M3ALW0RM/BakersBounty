package com.mcmodders.foodways.feast;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.npc.VillagerProfession;

import java.util.List;

/** Seats the one it is for when it is put on a chair in the planner. */
public class InvitationItem extends Item {

    public InvitationItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Invited invited) {
        ItemStack stack = Feasts.INVITATION.toStack();
        stack.set(Feasts.INVITED, invited);
        return stack;
    }

    public static ItemStack of(VillagerProfession profession) {
        return of(Invited.of(profession));
    }

    @Override
    public Component getName(ItemStack stack) {
        Invited invited = stack.get(Feasts.INVITED);
        return invited == null ? super.getName(stack) : Component.translatable("item.foodways.invitation.for", invited.getName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Invited invited = stack.get(Feasts.INVITED);
        if (invited != null) {
            invited.describeLikes().ifPresent(lines::add);
        }
    }
}
