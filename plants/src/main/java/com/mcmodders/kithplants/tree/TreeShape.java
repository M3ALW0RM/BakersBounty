package com.mcmodders.kithplants.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on a tree goes: a trunk, a branch on top of it and tiers of branches around it. The stronger the
 * trunk, the taller it gets and the more branches it holds. A branch is one block of wood, the limb, with leaves around it
 * that find the limb by which of the {@link Cell}s they are.
 */
public final class TreeShape {

    /**
     * Where a branch is attached.
     *
     * @param height of the limb in blocks above the root. The one on top goes up along with the trunk
     * @param facing away from the trunk, or up for the one on top
     * @param paired whether its tier has only two branches, which then also fill the corners on their other side
     */
    public record Slot(int height, Direction facing, boolean paired) {

        public BlockPos getLimb(BlockPos root) {
            BlockPos beside = root.above(height);
            return facing == Direction.UP ? beside : beside.relative(facing);
        }
    }

    /**
     * One block of leaves on a branch.
     *
     * @param out    away from the trunk, from the limb. To the east on the top branch
     * @param aside  clockwise from that. To the south on the top branch
     * @param from   how far the branch has to have grown to have it
     * @param sparse missing now and then on a tree that is out of place
     */
    public record Cell(int out, int aside, int up, int from, boolean sparse) {

        BlockPos from(BlockPos limb, Direction facing) {
            Direction away = facing == Direction.UP ? Direction.EAST : facing;
            return limb.relative(away, out).relative(away.getClockWise(), aside).above(up);
        }

        BlockPos toLimb(BlockPos leaves, Direction facing) {
            return leaves.subtract(from(BlockPos.ZERO, facing));
        }
    }

    /** By strength: how tall the trunk gets. */
    private static final int[] HEIGHTS = {3, 4, 7, 9};
    /** By strength: the height of each tier, and how many branches it has. The top one isn't in it. */
    private static final int[][][] TIERS = {{{1, 2}}, {{2, 4}}, {{2, 4}, {5, 2}}, {{4, 4}, {7, 4}}};
    public static final int TALLEST = 9;
    /** How far leaves are from the root at most: sideways, and above the trunk. */
    public static final int REACH = 3;
    public static final int CROWN = 1;
    /** A tier shows up once the trunk is this much taller. */
    private static final int BELOW_TOP = 2;

    /** Two steps as a sapling, and then one for each block of the trunk from the second on. */
    static final int FIRST_TRUNK = 2;

    /** Of a branch: a stub, some leaves, more leaves, and then all of them. */
    public static final int GROWN_BRANCH = 3;

    private static final int CORNER = 1;
    private static final List<Cell> SIDE = List.of(
            new Cell(1, 0, 0, 1, false), new Cell(0, 1, 0, 1, false), new Cell(0, 0, 1, 1, false),
            new Cell(1, 1, 0, 2, false), new Cell(1, -1, 0, 2, false), new Cell(2, 0, 0, 2, false), new Cell(1, 0, 1, 2, false),
            new Cell(2, 1, 0, 3, false), new Cell(2, -1, 0, 3, true), new Cell(1, 2, 0, 3, true),
            new Cell(0, 1, 1, 3, true), new Cell(1, 1, 1, 3, true), new Cell(1, -1, 1, 3, true), new Cell(2, 0, 1, 3, true),
            // The corner that belongs to the next branch, if there is one
            new Cell(0, -1, 0, 2, false));
    private static final int OTHER_CORNER = SIDE.size() - 1;
    private static final List<Cell> TOP = List.of(
            new Cell(1, 0, 0, 1, false), new Cell(-1, 0, 0, 1, false), new Cell(0, 1, 0, 1, false), new Cell(0, -1, 0, 1, false), new Cell(0, 0, 1, 1, false),
            new Cell(1, 0, 1, 2, false), new Cell(-1, 0, 1, 2, false), new Cell(0, 1, 1, 2, false), new Cell(0, -1, 1, 2, false),
            new Cell(CORNER, CORNER, 0, 2, false), new Cell(-CORNER, -CORNER, 0, 2, false), new Cell(CORNER, -CORNER, 0, 2, true), new Cell(-CORNER, CORNER, 0, 2, true),
            new Cell(2, 0, 0, 3, false), new Cell(-2, 0, 0, 3, false), new Cell(0, 2, 0, 3, false), new Cell(0, -2, 0, 3, false),
            // Makes the crown round
            new Cell(CORNER, CORNER, 1, 3, true), new Cell(-CORNER, -CORNER, 1, 3, true), new Cell(CORNER, -CORNER, 1, 3, true), new Cell(-CORNER, CORNER, 1, 3, true));
    public static final int MOST_CELLS = TOP.size();

    // Which cells have the fruits, in this order, so that few of them are spread out
    private static final int[] SIDE_FRUITS = {5, 3, 4, 0, 7, 1};
    private static final int[] TOP_FRUITS = {13, 14, 15, 16, 9, 10};

    private static final float SPARSE_PER_STEP_OFF = 0.17F;

    private TreeShape() {
    }

    static int getFullHeight(int strength) {
        return HEIGHTS[strength];
    }

    /** How many steps a tree this strong grows in all. */
    static int getMostGrown(int strength) {
        return HEIGHTS[strength];
    }

    /** How many blocks of trunk there are, or 0 for a sapling. */
    public static int getHeight(int grown) {
        return grown < FIRST_TRUNK ? 0 : grown;
    }

    /** How many branches a grown tree this strong holds. */
    public static int countSlots(int strength) {
        int count = 1;
        for (int[] tier : TIERS[strength]) {
            count += tier[1];
        }
        return count;
    }

    /**
     * All that a tree has at this height: the one on top, then from the ground up. Slots are only ever added to the end.
     *
     * @param seed the same number for the same tree
     */
    public static List<Slot> getSlots(int strength, int height, long seed) {
        List<Slot> slots = new ArrayList<>();
        if (height == 0) {
            return slots;
        }
        slots.add(new Slot(height, Direction.UP, false));
        int first = (int) (seed & 3);
        for (int[] tier : TIERS[strength]) {
            boolean paired = tier[1] == 2;
            for (int i = 0; tier[0] <= height - BELOW_TOP && i < tier[1]; i++) {
                slots.add(new Slot(tier[0], Direction.from2DDataValue(first + (paired ? 2 * i : i)), paired));
            }
            first++;
        }
        return slots;
    }

    /** From 1, a twig, to 4. Thinner toward the top. A trunk shows how strong it is as it grows. */
    static int getThickness(int strength, int height, int at) {
        int thickness = 1 + Math.round((float) strength * (height - 1) / (HEIGHTS[strength] - 1));
        return at > height * 0.6F ? Math.max(1, thickness - 1) : thickness;
    }

    static List<Cell> getCells(Direction facing) {
        return facing == Direction.UP ? TOP : SIDE;
    }

    /** Whether a branch has these leaves, if there is room for them. */
    static boolean hasCell(Slot slot, int part, int growth, int off, long seed) {
        Cell cell = getCells(slot.facing).get(part);
        if (growth < cell.from || slot.facing != Direction.UP && part == OTHER_CORNER && !slot.paired) {
            return false;
        }
        long roll = Mth.getSeed(slot.height * 7 + slot.facing.get3DDataValue(), part, (int) seed);
        return !cell.sparse || ((roll >> 8) & 255) / 256F >= off * SPARSE_PER_STEP_OFF;
    }

    /** Which fruit hangs from these leaves, or -1 if none ever does. */
    public static int getFruit(Direction facing, int part) {
        int[] fruits = facing == Direction.UP ? TOP_FRUITS : SIDE_FRUITS;
        for (int i = 0; i < fruits.length; i++) {
            if (fruits[i] == part) {
                return i;
            }
        }
        return -1;
    }

    /** The leaves that a fruit hangs from. */
    static BlockPos getFruitPos(Slot slot, BlockPos root, int fruit) {
        int part = (slot.facing == Direction.UP ? TOP_FRUITS : SIDE_FRUITS)[fruit];
        return getCells(slot.facing).get(part).from(slot.getLimb(root), slot.facing);
    }

    /** Where it hangs from those leaves, from the middle of their underside. On the top branch that is on the outside, as there are leaves below. */
    public static Vec3 getHangingPoint(Direction facing, int part) {
        if (facing != Direction.UP) {
            return Vec3.ZERO;
        }
        Cell cell = TOP.get(part);
        return new Vec3(Integer.signum(cell.out) * 0.66, 0.6, Integer.signum(cell.aside) * 0.66);
    }

    /** The limb that leaves at this position belong to. */
    static BlockPos getLimb(BlockPos leaves, Direction facing, int part) {
        List<Cell> cells = getCells(facing);
        return cells.get(Math.min(part, cells.size() - 1)).toLimb(leaves, facing);
    }

    /** The branch whose limb is here, or -1. */
    public static int findSlot(List<Slot> slots, Vec3i fromRoot) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).getLimb(BlockPos.ZERO).equals(fromRoot)) {
                return i;
            }
        }
        return -1;
    }
}
