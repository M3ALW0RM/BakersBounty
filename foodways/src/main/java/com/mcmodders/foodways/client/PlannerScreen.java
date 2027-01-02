package com.mcmodders.foodways.client;

import com.mcmodders.foodways.feast.DiningRoom;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.feast.Invited;
import com.mcmodders.foodways.feast.Mark;
import com.mcmodders.foodways.feast.PlannerMenu;
import com.mcmodders.foodways.feast.Seating;
import com.mcmodders.foodways.feast.TriangleBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** The dining room seen from above, where invitations are put on the chairs. */
public class PlannerScreen extends AbstractContainerScreen<PlannerMenu> {

    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation VILLAGER = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

    private static final int TEXT_X = 8;
    private static final int TEXT_Y = 20;
    private static final int TEXT_WIDTH = 160;
    private static final int LINE = 10;
    private static final int MAP_X = 178;
    private static final int MAP_Y = 8;
    private static final int MAP_SIZE = 200;
    /** Pixels for one block. */
    private static final int MIN_CELL = 6;
    private static final int MAX_CELL = 20;

    private static final int PANEL = 0xFFC6C6C6;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int SHADOW = 0xFF555555;
    private static final int FLOOR = 0xFF8B7B66;
    private static final int FLOOR_LINES = 0xFF7F705C;
    private static final int TABLE = 0xFFB98A52;
    private static final int TABLE_EDGE = 0xFF7A5630;
    private static final int GIFT_TABLE = 0xFFC77FA6;
    private static final int GIFT_TABLE_EDGE = 0xFF84496A;
    private static final int BAD_SEAT = 0xFFB0483C;
    private static final int HOST = 0xFFE8C04A;
    private static final int TEXT = 0xFF404040;
    private static final int PROBLEM = 0xFF9C2B1E;
    private static final int HOVER = 0x80FFFFFF;

    /** The part of the map that is drawn: all the furniture, in blocks. */
    private record View(int x, int z, int width, int depth, int cell, int left, int top) {
    }

    public PlannerScreen(PlannerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MAP_X + MAP_SIZE + 8;
        imageHeight = MAP_Y + MAP_SIZE + 8;
        inventoryLabelX = PlannerMenu.INVENTORY_X;
        inventoryLabelY = PlannerMenu.INVENTORY_Y - 11;
        titleLabelX = TEXT_X;
        titleLabelY = 8;
    }

    private View getView(DiningRoom room) {
        List<BlockPos> furniture = Stream.of(Mark.CHAIR, Mark.TABLE, Mark.GIFT_TABLE).flatMap(mark -> room.getAll(mark).stream()).toList();
        int x1 = furniture.stream().mapToInt(BlockPos::getX).min().orElse(0);
        int x2 = furniture.stream().mapToInt(BlockPos::getX).max().orElse(0);
        int z1 = furniture.stream().mapToInt(BlockPos::getZ).min().orElse(0);
        int z2 = furniture.stream().mapToInt(BlockPos::getZ).max().orElse(0);
        int width = x2 - x1 + 1;
        int depth = z2 - z1 + 1;
        int cell = Math.clamp(MAP_SIZE / Math.max(width, depth), MIN_CELL, MAX_CELL);
        return new View(x1, z1, width, depth, cell, leftPos + MAP_X + (MAP_SIZE - width * cell) / 2, topPos + MAP_Y + (MAP_SIZE - depth * cell) / 2);
    }

    private Optional<Seating.Seat> seatAt(double mouseX, double mouseY) {
        TriangleBlockEntity triangle = menu.getTriangle();
        if (triangle == null || mouseX < leftPos + MAP_X || mouseY < topPos + MAP_Y) {
            return Optional.empty();
        }
        View view = getView(triangle.getRoom().orElseThrow());
        int x = view.x + Math.floorDiv((int) Math.floor(mouseX) - view.left, view.cell);
        int z = view.z + Math.floorDiv((int) Math.floor(mouseY) - view.top, view.cell);
        return triangle.getSeating().seats().stream().filter(seat -> seat.pos().getX() == x && seat.pos().getZ() == z).findFirst();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        TriangleBlockEntity triangle = menu.getTriangle();
        Seating.Seat seat = seatAt(mouseX, mouseY).orElse(null);
        if (seat != null && triangle != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PlannerMenu.getButton(triangle.getRoom().orElseThrow(), seat.pos()));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        TriangleBlockEntity triangle = menu.getTriangle();
        if (triangle != null) {
            seatAt(mouseX, mouseY).ifPresent(seat -> {
                List<Component> lines = describe(triangle, seat);
                if (!lines.isEmpty()) {
                    graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
                }
            });
        }
    }

    private List<Component> describe(TriangleBlockEntity triangle, Seating.Seat seat) {
        List<Component> lines = new ArrayList<>();
        Optional<Invited> guest = triangle.getGuest(seat.pos());
        guest.ifPresent(invited -> {
            lines.add(triangle.isHostAt(seat.pos()) ? Component.translatable("screen.foodways.planner.host", invited.getName()) : invited.getName());
            invited.describeLikes().ifPresent(lines::add);
        });
        if (seat.head() && seat.isGood()) {
            lines.add(Component.translatable("seat.foodways.head").withStyle(ChatFormatting.GRAY));
        }
        ItemStack carried = menu.getCarried();
        Invited moving = carried.get(Feasts.INVITED);
        Component problem = !seat.isGood() ? seat.problem().getText() : moving == null ? null : triangle.getProblemSeating(seat.pos(), moving);
        if (problem != null) {
            lines.add(problem.copy().withStyle(ChatFormatting.RED));
        } else if (guest.isEmpty() && moving == null) {
            lines.add(Component.translatable("screen.foodways.planner.free"));
        }
        return lines;
    }

    // --- Drawing ---------------------------------------------------------------------------------------------------

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        drawBox(graphics, leftPos, topPos, imageWidth, imageHeight, LIGHT, SHADOW, PANEL);
        menu.slots.forEach(slot -> graphics.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18));

        int mapX = leftPos + MAP_X;
        int mapY = topPos + MAP_Y;
        drawBox(graphics, mapX - 1, mapY - 1, MAP_SIZE + 2, MAP_SIZE + 2, SHADOW, LIGHT, FLOOR);
        TriangleBlockEntity triangle = menu.getTriangle();
        if (triangle != null) {
            graphics.enableScissor(mapX, mapY, mapX + MAP_SIZE, mapY + MAP_SIZE);
            drawMap(graphics, triangle, seatAt(mouseX, mouseY).orElse(null));
            graphics.disableScissor();
            graphics.drawCenteredString(font, Component.translatable("screen.foodways.planner.north"), mapX + MAP_SIZE / 2, mapY + 2, LIGHT);
        }
    }

    private static void drawBox(GuiGraphics graphics, int x, int y, int width, int height, int upper, int lower, int inside) {
        graphics.fill(x, y, x + width, y + height, lower);
        graphics.fill(x, y, x + width - 1, y + height - 1, upper);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, inside);
    }

    private void drawMap(GuiGraphics graphics, TriangleBlockEntity triangle, @Nullable Seating.Seat hovered) {
        DiningRoom room = triangle.getRoom().orElseThrow();
        View view = getView(room);
        for (int x = Math.floorMod(view.left - leftPos - MAP_X, view.cell); x < MAP_SIZE; x += view.cell) {
            graphics.fill(leftPos + MAP_X + x, topPos + MAP_Y, leftPos + MAP_X + x + 1, topPos + MAP_Y + MAP_SIZE, FLOOR_LINES);
        }
        for (int y = Math.floorMod(view.top - topPos - MAP_Y, view.cell); y < MAP_SIZE; y += view.cell) {
            graphics.fill(leftPos + MAP_X, topPos + MAP_Y + y, leftPos + MAP_X + MAP_SIZE, topPos + MAP_Y + y + 1, FLOOR_LINES);
        }
        drawTables(graphics, view, room.getAll(Mark.TABLE), TABLE, TABLE_EDGE);
        drawTables(graphics, view, room.getAll(Mark.GIFT_TABLE), GIFT_TABLE, GIFT_TABLE_EDGE);

        for (Seating.Seat seat : triangle.getSeating().seats()) {
            int x = view.left + (seat.pos().getX() - view.x) * view.cell;
            int y = view.top + (seat.pos().getZ() - view.z) * view.cell;
            int size = Math.min(view.cell, 18);
            x += (view.cell - size) / 2;
            y += (view.cell - size) / 2;
            graphics.blitSprite(SLOT, x, y, size, size);
            if (!seat.isGood()) {
                graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, BAD_SEAT);
            } else if (triangle.isHostAt(seat.pos())) {
                graphics.renderOutline(x, y, size, size, HOST);
            }
            int inside = size - 2;
            Optional<Invited> guest = triangle.getGuest(seat.pos());
            if (guest.isPresent()) {
                drawFace(graphics, guest.get(), x + 1, y + 1, inside);
            }
            if (hovered != null && hovered.pos().equals(seat.pos())) {
                graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, HOVER);
            }
        }
    }

    private static void drawTables(GuiGraphics graphics, View view, List<BlockPos> blocks, int color, int edge) {
        for (BlockPos pos : blocks) {
            int x = view.left + (pos.getX() - view.x) * view.cell;
            int y = view.top + (pos.getZ() - view.z) * view.cell;
            graphics.fill(x, y, x + view.cell, y + view.cell, color);
            // An edge only where the table ends
            if (!blocks.contains(pos.north())) {
                graphics.fill(x, y, x + view.cell, y + 1, edge);
            }
            if (!blocks.contains(pos.south())) {
                graphics.fill(x, y + view.cell - 1, x + view.cell, y + view.cell, edge);
            }
            if (!blocks.contains(pos.west())) {
                graphics.fill(x, y, x + 1, y + view.cell, edge);
            }
            if (!blocks.contains(pos.east())) {
                graphics.fill(x + view.cell - 1, y, x + view.cell, y + view.cell, edge);
            }
        }
    }

    private void drawFace(GuiGraphics graphics, Invited guest, int x, int y, int size) {
        if (guest.player().isPresent()) {
            UUID id = guest.player().get();
            PlayerInfo info = minecraft.getConnection().getPlayerInfo(id);
            int face = size / 8 * 8;
            PlayerFaceRenderer.draw(graphics, info == null ? DefaultPlayerSkin.get(id) : info.getSkin(), x + (size - face) / 2, y + (size - face) / 2, Math.max(face, 8));
            return;
        }
        // A villager's head is 8 wide and 10 high, with the nose over it
        int width = size * 8 / 10;
        int left = x + (size - width) / 2;
        graphics.blit(VILLAGER, left, y, width, size, 8, 8, 8, 10, 64, 64);
        int nose = Math.max(width / 4, 1);
        graphics.blit(VILLAGER, left + (width - nose) / 2, y + size * 7 / 10, nose, size * 3 / 10, 26, 2, 2, 3, 64, 64);
        ResourceLocation clothes = guest.villager().orElseThrow().withPath(path -> "textures/entity/villager/profession/" + path + ".png");
        if (minecraft.getResourceManager().getResource(clothes).isPresent()) {
            graphics.blit(clothes, left, y, width, size, 8, 8, 8, 10, 64, 64);
            // The hat
            graphics.blit(clothes, left - 1, y - 1, width + 2, size + 1, 40, 8, 8, 10, 64, 64);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        TriangleBlockEntity triangle = menu.getTriangle();
        if (triangle == null) {
            return;
        }
        Seating seating = triangle.getSeating();
        int y = drawLine(graphics, Component.translatable("screen.foodways.planner.seats", seating.getGood().size(), seating.max()), TEXT_Y, TEXT);
        y = drawLine(graphics, Component.translatable("screen.foodways.planner.guests", triangle.getGuestCount()), y, TEXT) + 4;
        if (triangle.isFeasting()) {
            drawLine(graphics, Component.translatable("message.foodways.feast.running"), y, TEXT);
            return;
        }
        for (Component problem : triangle.getProblems()) {
            if (y < inventoryLabelY - LINE) {
                y = drawLine(graphics, problem, y, PROBLEM);
            }
        }
    }

    private int drawLine(GuiGraphics graphics, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, TEXT_WIDTH)) {
            graphics.drawString(font, line, TEXT_X, y, color, false);
            y += LINE;
        }
        return y;
    }
}
