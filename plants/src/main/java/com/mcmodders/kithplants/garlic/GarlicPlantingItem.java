package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/** A clove or seeds of garlic. Each goes into the free spot nearest to where the player aims, next to others if there are any. */
public class GarlicPlantingItem extends ItemNameBlockItem {

    private final boolean seeds;

    public GarlicPlantingItem(Block block, boolean seeds, Properties properties) {
        super(block, properties);
        this.seeds = seeds;
    }

    public static ItemStack of(Strain strain, boolean seeds, int count) {
        ItemStack stack = new ItemStack(seeds ? KithPlants.GARLIC_SEEDS.get() : KithPlants.GARLIC_CLOVE.get(), count);
        stack.set(Foodways.STRAIN, strain);
        describe(stack);
        return stack;
    }

    // Planting

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof GarlicBlockEntity bed)) {
            return super.place(context);
        }
        if (!bed.hasRoom()) {
            return InteractionResult.FAIL;
        }
        plant(bed, context);
        Player player = context.getPlayer();
        BlockState state = bed.getBlockState();
        SoundType sound = state.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
        context.getItemInHand().consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof GarlicBlockEntity bed) {
            bed.clear();
            plant(bed, context);
        }
        return true;
    }

    private void plant(GarlicBlockEntity bed, BlockPlaceContext context) {
        Strain strain = Strain.of(context.getItemInHand());
        bed.plant(strain == null ? GarlicBlock.WILD : strain, seeds, context.getClickLocation());
    }

    // The item

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        super.verifyComponentsAfterLoad(stack);
        describe(stack);
    }

    /** Everything about a clove follows from its strain. This writes it down for recipes. Seeds aren't cooked. */
    private static void describe(ItemStack stack) {
        if (stack.is(KithPlants.GARLIC_CLOVE)) {
            Looks looks = stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks();
            int weight = GarlicLooks.weight(looks);
            stack.set(Foodways.WEIGHT, weight);
            stack.set(DataComponents.MAX_STACK_SIZE, Math.min(DEFAULT_MAX_STACK_SIZE, KithPlants.MAX_STACK_WEIGHT / weight));
            stack.set(Foodways.IN_DISH, GarlicLooks.inDish(looks));
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack)
                : Component.translatable(seeds ? "item.kithplants.named_seeds" : "item.kithplants.named_clove", name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(GarlicLooks.describe(stack.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks()));
    }
}
