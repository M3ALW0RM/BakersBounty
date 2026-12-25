package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A bowl of water for this mod's recipes. Filled by using a vanilla bowl on a water source, which is not used up. */
@EventBusSubscriber(modid = BakersBounty.MODID)
public class WaterBowlItem extends Item {

    public WaterBowlItem(Properties properties) {
        super(properties);
    }

    // The empty bowl is a vanilla item, so filling it has to hook the use event
    @SubscribeEvent
    public static void fillBowl(PlayerInteractEvent.RightClickItem event) {
        ItemStack bowl = event.getItemStack();
        if (!bowl.is(Items.BOWL)) {
            return;
        }

        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos) || !level.getFluidState(pos).is(FluidTags.WATER)) {
            return;
        }

        if (!level.isClientSide) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            player.awardStat(Stats.ITEM_USED.get(Items.BOWL));
            player.setItemInHand(event.getHand(),
                    ItemUtils.createFilledResult(bowl, player, new ItemStack(ModItems.WATER_BOWL.get())));
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }
}
