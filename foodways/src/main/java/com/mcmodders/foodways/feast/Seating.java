package com.mcmodders.foodways.feast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The seats of a dining room as its marks and blocks are now. Both sides read it, so that the planner and the outlines
 * show what the feast will go by.
 */
public record Seating(List<Seat> seats, int max) {

    /** What lies this low is no obstacle, such as a carpet. */
    private static final double LOW = 0.2;
    private static final double STAIR_SEAT = 0.5;

    /** Why nobody can sit on a marked chair. */
    public enum Problem {
        NOT_A_SEAT, BLOCKED_ABOVE, NO_TABLE, NO_SPACE, TOO_MANY;

        public Component getText() {
            return Component.translatable("seat.foodways." + name().toLowerCase(Locale.ROOT));
        }
    }

    /**
     * @param facing where the table is
     * @param height how high above the bottom of its block the seat is
     * @param table  a number for the table it is at, or -1
     * @param head   whether it is at a short end of a long table
     */
    public record Seat(BlockPos pos, Direction facing, double height, int table, boolean head, @Nullable Problem problem) {

        public boolean isGood() {
            return problem == null;
        }

        /** The spaces beside and behind it, one of which a guest sits down from. */
        public List<BlockPos> getSpaces() {
            return List.of(pos.relative(facing.getClockWise()), pos.relative(facing.getCounterClockWise()), pos.relative(facing.getOpposite()));
        }
    }

    /** Marked blocks that touch. Only a full rectangle that is longer than wide has a head. */
    private record Table(int number, @Nullable Direction.Axis length) {
    }

    public static Seating read(BlockGetter level, DiningRoom room) {
        Map<BlockPos, Table> tables = findTables(room);
        List<Seat> seats = new ArrayList<>();
        int max = room.getMaxSeats();
        int good = 0;
        for (BlockPos pos : room.getAll(Mark.CHAIR)) {
            Seat seat = read(level, room, tables, pos);
            if (seat.isGood() && ++good > max) {
                seat = new Seat(pos, seat.facing, seat.height, seat.table, seat.head, Problem.TOO_MANY);
            }
            seats.add(seat);
        }
        return new Seating(seats, max);
    }

    public Optional<Seat> at(BlockPos pos) {
        return seats.stream().filter(seat -> seat.pos.equals(pos)).findFirst();
    }

    public List<Seat> getGood() {
        return seats.stream().filter(Seat::isGood).toList();
    }

    private static Seat read(BlockGetter level, DiningRoom room, Map<BlockPos, Table> tables, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean stairs = state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM;
        VoxelShape shape = state.getCollisionShape(level, pos);
        double height = stairs ? STAIR_SEAT : shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);

        // Whoever sits on stairs has the high side behind them, if there is a table in front
        Direction facing = stairs ? state.getValue(StairBlock.FACING).getOpposite() : Direction.NORTH;
        Table table = findTable(tables, pos, facing);
        if (table == null) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (table == null && findTable(tables, pos, direction) != null) {
                    table = findTable(tables, pos, direction);
                    facing = direction;
                }
            }
        }

        Problem problem = null;
        if (height <= LOW || height > 1) {
            problem = Problem.NOT_A_SEAT;
        } else if (!isFree(level, pos.above())) {
            problem = Problem.BLOCKED_ABOVE;
        } else if (table == null) {
            problem = Problem.NO_TABLE;
        }
        Seat seat = new Seat(pos, facing, height, table == null ? -1 : table.number,
                table != null && table.length == facing.getAxis(), problem);
        if (problem == null && !seat.getSpaces().stream().allMatch(space -> isSpace(level, room, space))) {
            return new Seat(pos, facing, height, seat.table, seat.head, Problem.NO_SPACE);
        }
        return seat;
    }

    private static boolean isSpace(BlockGetter level, DiningRoom room, BlockPos pos) {
        Mark mark = room.getMark(pos);
        return mark != Mark.CHAIR && mark != Mark.TABLE && isFree(level, pos) && isFree(level, pos.above());
    }

    static boolean isFree(BlockGetter level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= LOW;
    }

    /** A table can be a step higher or lower than the chair, such as a plate on a fence post. */
    @Nullable
    private static Table findTable(Map<BlockPos, Table> tables, BlockPos chair, Direction direction) {
        BlockPos beside = chair.relative(direction);
        Table table = tables.get(beside);
        if (table == null) {
            table = tables.get(beside.above());
        }
        return table == null ? tables.get(beside.below()) : table;
    }

    private static Map<BlockPos, Table> findTables(DiningRoom room) {
        Map<BlockPos, Table> tables = new HashMap<>();
        int number = 0;
        for (BlockPos start : room.getAll(Mark.TABLE)) {
            if (tables.containsKey(start)) {
                continue;
            }
            List<BlockPos> blocks = new ArrayList<>();
            Deque<BlockPos> open = new ArrayDeque<>(List.of(start));
            while (!open.isEmpty()) {
                BlockPos pos = open.poll();
                if (room.getMark(pos) == Mark.TABLE && !blocks.contains(pos)) {
                    blocks.add(pos);
                    Direction.Plane.HORIZONTAL.forEach(direction -> open.add(pos.relative(direction)));
                }
            }
            int width = span(blocks, Direction.Axis.X);
            int depth = span(blocks, Direction.Axis.Z);
            Direction.Axis length = width * depth != blocks.size() || width == depth ? null : width > depth ? Direction.Axis.X : Direction.Axis.Z;
            Table table = new Table(number++, length);
            blocks.forEach(pos -> tables.put(pos, table));
        }
        return tables;
    }

    private static int span(List<BlockPos> blocks, Direction.Axis axis) {
        return blocks.stream().mapToInt(pos -> pos.get(axis)).max().orElse(0)
                - blocks.stream().mapToInt(pos -> pos.get(axis)).min().orElse(0) + 1;
    }
}
