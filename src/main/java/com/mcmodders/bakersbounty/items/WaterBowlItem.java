package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.playtest.PlaytestLog;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A bowl of water for making dough. Filled by using a vanilla bowl on a water source, which is not used up.
 * It holds enough water for {@link #USES} doughs, tracked as item damage, and then turns back into an empty bowl.
 */
@EventBusSubscriber(modid = BakersBounty.MODID)
public class WaterBowlItem extends Item {

    public static final int USES = 4;
    private static final int BAR_COLOR = 0x487EE2;

    public WaterBowlItem(Properties properties) {
        super(properties.durability(USES).setNoRepair());
    }

    /** The bowl after pouring out water for one dough. */
    public static ItemStack pour(ItemStack bowl) {
        int used = bowl.getDamageValue() + 1;
        if (used >= USES) {
            return new ItemStack(Items.BOWL);
        }
        ItemStack result = bowl.copyWithCount(1);
        result.setDamageValue(used);
        return result;
    }

    /** Sets it down, for flour to make a starter in it. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        return StarterItem.setDown(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.bakersbounty.water_bowl").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    /** Tops up a partly used bowl. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bowl = player.getItemInHand(hand);
        BlockPos water = bowl.isDamaged() ? findWater(level, player) : null;
        if (water == null) {
            return InteractionResultHolder.pass(bowl);
        }

        playFill(level, player, water);
        bowl.setDamageValue(0);
        return InteractionResultHolder.sidedSuccess(bowl, level.isClientSide);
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
        BlockPos water = findWater(level, player);
        if (water == null) {
            return;
        }

        playFill(level, player, water);
        if (!level.isClientSide) {
            player.awardStat(Stats.ITEM_USED.get(Items.BOWL));
            player.setItemInHand(event.getHand(),
                    ItemUtils.createFilledResult(bowl, player, new ItemStack(ModItems.WATER_BOWL.get())));
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    /** The water source the player is looking at, or null. */
    @Nullable
    private static BlockPos findWater(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        return level.mayInteract(player, pos) && level.getFluidState(pos).is(FluidTags.WATER) ? pos : null;
    }

    private static void playFill(Level level, Player player, BlockPos water) {
        if (!level.isClientSide) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, water);
            PlaytestLog.record(level, player, water, "bowl_fill", "", "");
        }
    }
}
