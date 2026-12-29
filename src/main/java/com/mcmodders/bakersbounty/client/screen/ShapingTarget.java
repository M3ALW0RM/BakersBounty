package com.mcmodders.bakersbounty.client.screen;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughShaping;
import com.mcmodders.bakersbounty.network.ShapeDoughBlockPayload;
import com.mcmodders.bakersbounty.network.ShapeDoughPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

/** The dough the shaping wheel is open for. */
public interface ShapingTarget {

    /** One slice of the wheel. Big means one big flatbread, where the dough could also make several small ones. */
    record Choice(DoughShape shape, boolean big) {

        static final Choice TWIST = new Choice(DoughShape.TWIST, false);
        static final Choice FLATBREAD = new Choice(DoughShape.FLATBREAD, false);
        static final Choice BIG_FLATBREAD = new Choice(DoughShape.FLATBREAD, true);
        static final Choice LOAF = new Choice(DoughShape.LOAF, false);
        static final Choice BALL = new Choice(DoughShape.BALL, false);

        /** Those of these that this many balls are enough for. */
        static List<Choice> fitting(int balls, Choice... choices) {
            return Arrays.stream(choices).filter(choice -> choice.getBalls() <= Math.max(1, balls)).toList();
        }

        /** How many balls one of these takes. */
        int getBalls() {
            return shape.getBalls(big);
        }

        Component getName() {
            return big ? Component.translatable("dough_shape.bakersbounty.big_flatbread") : shape.getName();
        }
    }

    /** The dough as an item, or empty once it is gone or can't be shaped any more. */
    ItemStack getDough();

    /** Clockwise from the top. */
    List<Choice> getChoices();

    DoughShaping.Plan plan(Choice choice);

    /** Whether the dough already has this shape. */
    boolean isCurrent(Choice choice);

    void pick(Choice choice);

    /** Dough in the player's hand. */
    record InHand(Player player, InteractionHand hand) implements ShapingTarget {

        @Override
        public ItemStack getDough() {
            ItemStack stack = player.getItemInHand(hand);
            return stack.getItem() instanceof DoughItem ? stack : ItemStack.EMPTY;
        }

        @Override
        public List<Choice> getChoices() {
            int balls = getDough().getItem() instanceof DoughItem dough ? dough.getBalls() * getDough().getCount() : 0;
            return Choice.fitting(balls, Choice.TWIST, Choice.LOAF, Choice.BIG_FLATBREAD, Choice.FLATBREAD);
        }

        @Override
        public DoughShaping.Plan plan(Choice choice) {
            return DoughShaping.plan(player, getDough(), choice.shape(), choice.big());
        }

        @Override
        public boolean isCurrent(Choice choice) {
            return getDough().getItem() instanceof DoughItem dough && dough.getShape() == choice.shape() && dough.isBig() == choice.big();
        }

        @Override
        public void pick(Choice choice) {
            PacketDistributor.sendToServer(new ShapeDoughPayload(hand, choice.shape(), choice.big()));
        }
    }

    /** Kneaded dough lying on a block. */
    record OnBlock(Player player, BlockPos pos) implements ShapingTarget {

        @Nullable
        private DoughBlockEntity find() {
            return player.canInteractWithBlock(pos, 0) && player.level().getBlockEntity(pos) instanceof DoughBlockEntity dough
                    && dough.canShape() ? dough : null;
        }

        @Override
        public ItemStack getDough() {
            DoughBlockEntity dough = find();
            return dough == null ? ItemStack.EMPTY : dough.getContents();
        }

        @Override
        public List<Choice> getChoices() {
            DoughBlockEntity dough = find();
            return Choice.fitting(dough == null ? 0 : dough.getBalls(),
                    Choice.TWIST, Choice.LOAF, Choice.BALL, Choice.BIG_FLATBREAD, Choice.FLATBREAD);
        }

        @Override
        public DoughShaping.Plan plan(Choice choice) {
            DoughBlockEntity dough = find();
            return dough == null ? DoughShaping.Plan.NONE : DoughShaping.plan(player, dough, choice.shape(), choice.big());
        }

        @Override
        public boolean isCurrent(Choice choice) {
            return false;
        }

        @Override
        public void pick(Choice choice) {
            PacketDistributor.sendToServer(new ShapeDoughBlockPayload(pos, choice.shape(), choice.big()));
        }
    }
}
