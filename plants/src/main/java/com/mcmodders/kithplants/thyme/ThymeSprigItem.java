package com.mcmodders.kithplants.thyme;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * A sprig of thyme, which is an ingredient and a cutting both. It grows into the same bush that it came from, in the
 * ground or in a flower pot. Used on the underside of a block, a bunch of them is hung up to dry.
 */
public class ThymeSprigItem extends ItemNameBlockItem {

    public ThymeSprigItem(Block bush, Properties properties) {
        super(bush, properties);
    }

    public static ItemStack of(Strain strain, int count) {
        ItemStack stack = new ItemStack(KithPlants.THYME_SPRIG.get(), count);
        stack.set(Foodways.STRAIN, strain);
        ThymeLooks.applyTo(stack, false);
        return stack;
    }

    /** What it is once it is dry. */
    static ItemStack dry(ItemStack sprigs) {
        ItemStack dried = sprigs.transmuteCopy(KithPlants.DRIED_THYME);
        ThymeLooks.applyTo(dried, true);
        return dried;
    }

    private static Strain getStrain(ItemStack stack) {
        Strain strain = Strain.of(stack);
        return strain == null ? ThymeLooks.WILD : strain;
    }

    // Planting and hanging

    /** Before the pot itself is asked, which only knows plants that are all the same. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!level.getBlockState(pos).is(Blocks.FLOWER_POT) || player == null || player.getCooldowns().isOnCooldown(this)
                || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.PASS;
        }
        BlockState potted = KithPlants.POTTED_THYME.get().defaultBlockState();
        level.setBlockAndUpdate(pos, potted);
        if (level.getBlockEntity(pos) instanceof ThymeBlockEntity bush) {
            bush.plant(getStrain(stack));
        }
        finish(context, potted, pos);
        stack.consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getClickedFace() != Direction.DOWN) {
            return super.place(context);
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState hanging = KithPlants.THYME_BUNCH.get().defaultBlockState();
        if (!context.canPlace() || !hanging.canSurvive(level, pos) || !level.setBlockAndUpdate(pos, hanging)) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        int count = Math.min(stack.getCount(), ThymeBunchBlockEntity.MOST_SPRIGS);
        if (level.getBlockEntity(pos) instanceof ThymeBunchBlockEntity bunch) {
            bunch.hang(of(getStrain(stack), count));
        }
        finish(context, hanging, pos);
        stack.consume(count, context.getPlayer());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void finish(UseOnContext context, BlockState state, BlockPos pos) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        SoundType sound = KithPlants.THYME_BUSH.get().defaultBlockState().getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, state));
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ThymeBlockEntity bush) {
            bush.plant(getStrain(context.getItemInHand()));
        }
        return true;
    }

    // The item

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        ThymeLooks.applyTo(stack, false);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = ThymeLooks.of(stack).name();
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.kithplants.named_sprig", name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(ThymeLooks.describe(ThymeLooks.of(stack)));
    }

    /** Stronger than fresh, but it can't be planted any more. */
    public static class Dried extends Item {

        public Dried(Properties properties) {
            super(properties);
        }

        @Override
        public void verifyComponentsAfterLoad(ItemStack stack) {
            super.verifyComponentsAfterLoad(stack);
            ThymeLooks.applyTo(stack, true);
        }

        @Override
        public Component getName(ItemStack stack) {
            String name = ThymeLooks.of(stack).name();
            return name.isEmpty() ? super.getName(stack) : Component.translatable("item.kithplants.named_dried", name);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(ThymeLooks.describe(ThymeLooks.of(stack)));
        }
    }
}
