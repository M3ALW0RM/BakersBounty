package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Roastable;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** What comes off a tree. All of it carries the strain of the branch or trunk that it is from. */
public final class TreeItem {

    private TreeItem() {
    }

    public static ItemStack of(Item item, Strain strain, int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(Foodways.STRAIN, strain);
        item.verifyComponentsAfterLoad(stack);
        return stack;
    }

    /** By its variety, if it has a name. */
    private static Component name(ItemStack stack, TreeKind kind, Component plain, String named) {
        String variety = TreeLooks.of(stack, kind).looks().name();
        return variety.isEmpty() ? plain : Component.translatable(named, variety);
    }

    /** A chestnut, which can also be roasted or ground, or a pit. It grows into something like the tree it is from. */
    public static class Seed extends ItemNameBlockItem implements Roastable {

        private static final int PILE_SIZE = 8;

        private final TreeKind kind;

        public Seed(TreeKind kind, Block block, Properties properties) {
            super(block, properties);
            this.kind = kind;
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
            if (!super.placeBlock(context, state)) {
                return false;
            }
            if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof TreeBlockEntity tree) {
                tree.plant(kind, TreeLooks.of(context.getItemInHand(), kind));
            }
            return true;
        }

        /** Only chestnuts, and not pits. */
        @Override
        public ItemStack getRoasted(ItemStack stack) {
            return isFruit() ? of(KithPlants.ROASTED_CHESTNUT.get(), TreeLooks.of(stack, kind), 1) : ItemStack.EMPTY;
        }

        @Override
        public int getPileSize() {
            return PILE_SIZE;
        }

        private boolean isFruit() {
            return kind.getFruit() == this;
        }

        @Override
        public void verifyComponentsAfterLoad(ItemStack stack) {
            super.verifyComponentsAfterLoad(stack);
            if (isFruit()) {
                TreeLooks.applyTo(stack, kind, false);
            }
        }

        @Override
        public Component getName(ItemStack stack) {
            return name(stack, kind, super.getName(stack), isFruit() ? "item.kithplants.named_fruit" : "item.kithplants.named_pit");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            TreeLooks.describe(lines, kind, TreeLooks.of(stack, kind), false);
        }
    }

    /** Eating one leaves the pit. */
    public static class Plum extends Item {

        public Plum(Properties properties) {
            super(properties);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
            ItemStack pit = of(KithPlants.PLUM_PIT.get(), TreeLooks.of(stack, TreeKind.PLUM), 1);
            ItemStack rest = super.finishUsingItem(stack, level, eater);
            if (!(eater instanceof Player player) || player.hasInfiniteMaterials()) {
                return rest;
            }
            if (rest.isEmpty()) {
                return pit;
            }
            player.getInventory().placeItemBackInInventory(pit);
            return rest;
        }

        @Override
        public void verifyComponentsAfterLoad(ItemStack stack) {
            super.verifyComponentsAfterLoad(stack);
            TreeLooks.applyTo(stack, TreeKind.PLUM, false);
        }

        @Override
        public Component getName(ItemStack stack) {
            return name(stack, TreeKind.PLUM, super.getName(stack), "item.kithplants.named_fruit");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            TreeLooks.describe(lines, TreeKind.PLUM, TreeLooks.of(stack, TreeKind.PLUM), false);
        }
    }

    /** Without its pit. In a dish it is simply plum, and half the weight. */
    public static class PlumHalf extends Item {

        public PlumHalf(Properties properties) {
            super(properties);
        }

        @Override
        public void verifyComponentsAfterLoad(ItemStack stack) {
            super.verifyComponentsAfterLoad(stack);
            TreeLooks.applyTo(stack, TreeKind.PLUM, false);
            Looks looks = TreeLooks.of(stack, TreeKind.PLUM).looks();
            stack.set(Foodways.WEIGHT, TreeLooks.weight(looks) / 2);
            stack.set(DataComponents.MAX_STACK_SIZE, DEFAULT_MAX_STACK_SIZE);
            stack.set(DataComponents.FOOD, TreeLooks.halfFood(looks));
        }

        @Override
        public Component getName(ItemStack stack) {
            return name(stack, TreeKind.PLUM, super.getName(stack), "item.kithplants.named_half");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(TreeLooks.describe(TreeKind.PLUM, TreeLooks.of(stack, TreeKind.PLUM).looks()));
        }
    }

    public static class RoastedChestnut extends Item {

        public RoastedChestnut(Properties properties) {
            super(properties);
        }

        @Override
        public void verifyComponentsAfterLoad(ItemStack stack) {
            super.verifyComponentsAfterLoad(stack);
            TreeLooks.applyTo(stack, TreeKind.CHESTNUT, true);
        }

        @Override
        public Component getName(ItemStack stack) {
            return name(stack, TreeKind.CHESTNUT, super.getName(stack), "item.kithplants.named_roasted_chestnut");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(TreeLooks.describe(TreeKind.CHESTNUT, TreeLooks.of(stack, TreeKind.CHESTNUT).looks()));
        }
    }

    /** A cut branch, to graft onto a stub of any of our trees. */
    public static class Cutting extends Item {

        private final TreeKind kind;

        public Cutting(TreeKind kind, Properties properties) {
            super(properties);
            this.kind = kind;
        }

        public TreeKind getKind() {
            return kind;
        }

        @Override
        public Component getName(ItemStack stack) {
            return name(stack, kind, super.getName(stack), "item.kithplants.named_branch");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            if (stack.has(KithPlants.UNPROVEN)) {
                TreeLooks.describeUnproven(lines, TreeLooks.of(stack, kind));
            } else {
                TreeLooks.describe(lines, kind, TreeLooks.of(stack, kind), true);
            }
        }
    }
}
