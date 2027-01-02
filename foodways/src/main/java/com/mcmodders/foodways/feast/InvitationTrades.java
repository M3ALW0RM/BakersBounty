package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.Foodways;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * Experienced villagers sell the invitation of their profession, besides all their other trades. It is added when
 * somebody talks to them, so that it never takes the place of another trade and villagers from before have it too.
 */
@EventBusSubscriber(modid = Foodways.MODID)
public final class InvitationTrades {

    private static final int FROM_LEVEL = 3;
    private static final int USES = 4;
    private static final int XP = 5;

    private InvitationTrades() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTalk(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide && event.getTarget() instanceof Villager villager && !villager.isBaby() && !villager.isTrading()) {
            addTo(villager);
        }
    }

    public static void addTo(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (villager.getVillagerData().getLevel() < FROM_LEVEL || !Invited.canInvite(profession)) {
            return;
        }
        ItemStack invitation = InvitationItem.of(profession);
        MerchantOffers offers = villager.getOffers();
        if (offers.stream().noneMatch(offer -> ItemStack.isSameItemSameComponents(offer.getResult(), invitation))) {
            // The price never changes
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), Optional.of(new ItemCost(Items.PAPER)), invitation, USES, XP, 0));
        }
    }
}
