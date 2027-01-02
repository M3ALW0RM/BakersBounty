package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import javax.annotation.Nullable;
import java.util.List;

/** Dry beans, which are both an ingredient and the seed. One that climbs is used on a fence post, and a bush goes anywhere there is soil. */
public class BeanItem extends ItemNameBlockItem {

    public BeanItem(Block plant, Properties properties) {
        super(plant, properties);
    }

    public static ItemStack of(Bean bean, int count) {
        ItemStack stack = new ItemStack(KithPlants.BEAN.get(), count);
        stack.set(KithPlants.GENES, bean.genes());
        stack.set(Foodways.STRAIN, bean.strain());
        BeanLooks.applyTo(stack, false);
        return stack;
    }

    // Planting

    /** Why it can't be planted where the player aims, or null if it can or that is no place for a plant at all. */
    @Nullable
    public static Component getProblemPlanting(Level level, BlockPos pos, Direction face, ItemStack beans) {
        if (BeanPart.isPost(level.getBlockState(pos))) {
            return BeanPart.isSoil(level.getBlockState(pos.below())) ? null : Component.translatable("overlay.kithplants.bean.needs_soil");
        }
        return face == Direction.UP && BeanPart.isSoil(level.getBlockState(pos)) && level.getBlockState(pos.above()).canBeReplaced()
                && BeanLooks.height(BeanLooks.of(beans).looks()) > 1 ? Component.translatable("overlay.kithplants.bean.needs_post") : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState post = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (!BeanPart.isPost(post)) {
            return super.useOn(context);
        }
        ItemStack stack = context.getItemInHand();
        if (getProblemPlanting(level, pos, context.getClickedFace(), stack) != null || player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }
        BeanBlockEntity.wrap(level, pos, post, 0);
        if (level.getBlockEntity(pos) instanceof BeanBlockEntity plant) {
            plant.plant(Bean.of(stack));
        }
        BlockState vine = level.getBlockState(pos);
        if (player instanceof ServerPlayer planter) {
            CriteriaTriggers.PLACED_BLOCK.trigger(planter, pos, stack);
        }
        SoundType sound = vine.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, vine));
        stack.consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** In the open there is only room for a bush. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return BeanLooks.height(BeanLooks.of(context.getItemInHand()).looks()) == 1 && super.canPlace(context, state);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BeanBlockEntity plant) {
            plant.plant(Bean.of(context.getItemInHand()));
        }
        return true;
    }

    // The item

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        // Without a strain it stands for a handful from a bag, see BeanBagItem
        if (stack.has(Foodways.STRAIN)) {
            BeanLooks.applyTo(stack, false);
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        Strain strain = stack.getOrDefault(Foodways.STRAIN, BeanLooks.WILD);
        return strain.looks().name().isEmpty() ? BeanLooks.name(strain.looks(), false) : Component.literal(strain.looks().name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        Strain strain = stack.getOrDefault(Foodways.STRAIN, BeanLooks.WILD);
        lines.add(BeanLooks.describeLooks(strain.looks()));
        lines.add(BeanLooks.describeGrowth(strain));
    }
}
