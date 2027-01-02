package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.feast.BeaterItem;
import com.mcmodders.foodways.feast.DiningRoom;
import com.mcmodders.foodways.feast.DiningRooms;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.feast.GiftBlockEntity;
import com.mcmodders.foodways.feast.Invited;
import com.mcmodders.foodways.feast.Mark;
import com.mcmodders.foodways.feast.Seating;
import com.mcmodders.foodways.feast.TriangleBlockEntity;
import com.mcmodders.foodways.feast.TriangleItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Shows dining rooms: their outlines while a triangle or beater is held, and the text at the crosshair. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class FeastClient {

    private static final int ROOM_COLOR = 0xF2E3C0;
    private static final int PROBLEM_COLOR = 0xFF5A4A;
    private static final double SHOWN_WITHIN = 48;
    private static final float FILL = 0.28F;
    /** Just outside the block, so that they don't flicker. */
    private static final double OUTSIDE = 0.01;

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Feasts.TRIANGLE_ENTITY.get(), TriangleRenderer::new);
        event.registerBlockEntityRenderer(Feasts.GIFT_ENTITY.get(), GiftRenderer::new);
        event.registerEntityRenderer(Feasts.GUEST_ENTITY.get(), GuestRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Feasts.PLANNER.get(), PlannerScreen::new);
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Foodways.id("feast"), FeastClient::renderText);
    }

    /** The seal of an invitation: red for a player, and a color of its own for every profession. */
    @SubscribeEvent
    public static void registerColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? 0xFFFFFFFF : getSealColor(stack.get(Feasts.INVITED)), Feasts.INVITATION);
    }

    private static int getSealColor(@Nullable Invited invited) {
        // Steps of the golden ratio keep neighbors apart, however many professions there are
        return invited == null ? 0xFFB0B0B0 : invited.getProfession().map(BuiltInRegistries.VILLAGER_PROFESSION::getId)
                .map(number -> FastColor.ARGB32.opaque(Mth.hsvToRgb(number * 0.618F % 1, 0.6F, 0.95F))).orElse(0xFFD8403A);
    }

    /** Whether the text at the crosshair is about the room, and not about the food in it. */
    static boolean isMarking(Player player) {
        return player.getMainHandItem().is(Feasts.BEATER) || player.getMainHandItem().is(Feasts.TRIANGLE_ITEM);
    }

    private static ItemStack getHeld(Player player, Item item) {
        return player.getMainHandItem().is(item) ? player.getMainHandItem() : player.getOffhandItem().is(item) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    // --- The text at the crosshair ---------------------------------------------------------------------------------

    private static void renderText(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (OverlayPanel.isAvailable(minecraft) && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            OverlayPanel.draw(graphics, getLines(minecraft, hit));
        }
    }

    private static List<Component> getLines(Minecraft minecraft, BlockHitResult hit) {
        Level level = minecraft.level;
        ItemStack held = minecraft.player.getMainHandItem();
        if (level.getBlockEntity(hit.getBlockPos()) instanceof TriangleBlockEntity triangle && triangle.getRoom().isPresent()) {
            return describe(triangle, held);
        }
        if (level.getBlockEntity(hit.getBlockPos()) instanceof GiftBlockEntity gifts && gifts.getNearest(hit.getLocation()) >= 0) {
            return List.of(Component.translatable("overlay.foodways.gift", gifts.getGift(gifts.getNearest(hit.getLocation())).from().getName()));
        }
        if (held.is(Feasts.BEATER)) {
            return describeMark(level, held, hit.getBlockPos());
        }
        return held.is(Feasts.TRIANGLE_ITEM) ? describePicking(minecraft, held, hit) : List.of();
    }

    private static MutableComponent gray(String key, Object... arguments) {
        return Component.translatable(key, arguments).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent red(Component problem) {
        return problem.copy().withStyle(ChatFormatting.RED);
    }

    private static List<Component> describe(TriangleBlockEntity triangle, ItemStack held) {
        List<Component> lines = new ArrayList<>();
        if (triangle.isFeasting()) {
            lines.add(Component.translatable("message.foodways.feast.running"));
            return lines;
        }
        lines.add(Component.translatable("overlay.foodways.feast.status", triangle.getSeating().getGood().size(), triangle.getGuestCount()));
        if (held.is(Feasts.BEATER)) {
            List<Component> problems = triangle.getProblems();
            problems.forEach(problem -> lines.add(red(problem)));
            if (problems.isEmpty()) {
                lines.add(gray("overlay.foodways.feast.call", Component.keybind("key.use")));
            }
        } else {
            lines.add(gray(held.is(Items.PAPER) ? "overlay.foodways.feast.paper" : "overlay.foodways.feast.plan", Component.keybind("key.use")));
        }
        return lines;
    }

    private static List<Component> describeMark(Level level, ItemStack beater, BlockPos clicked) {
        Mark mark = BeaterItem.getMark(beater);
        BlockPos target = BeaterItem.getTarget(level, clicked);
        List<Component> lines = new ArrayList<>();
        Component problem = BeaterItem.getProblem(level, target, mark);
        TriangleBlockEntity triangle = BeaterItem.findRoom(level, target, mark).orElse(null);
        Mark there = triangle == null ? Mark.NONE : triangle.getRoom().orElseThrow().getMark(target);
        if (there != Mark.NONE) {
            lines.add(there.getName());
        }
        if (there == Mark.CHAIR) {
            triangle.getSeating().at(target).ifPresent(seat -> {
                if (!seat.isGood()) {
                    lines.add(red(seat.problem().getText()));
                } else if (seat.head()) {
                    lines.add(gray("seat.foodways.head"));
                }
            });
        }
        if (problem != null) {
            lines.add(red(problem));
        } else if (there != mark) {
            lines.add(gray("overlay.foodways.beater.mark", Component.keybind("key.use"), mark.getName()));
        }
        if (triangle != null && mark == Mark.CHAIR) {
            lines.add(gray("overlay.foodways.beater.seats", triangle.getSeating().getGood().size(), triangle.getSeating().max()));
        }
        lines.add(gray("overlay.foodways.beater.wheel", Component.keybind("key.sneak"), Component.keybind("key.use")));
        return lines;
    }

    private static List<Component> describePicking(Minecraft minecraft, ItemStack held, BlockHitResult hit) {
        Level level = minecraft.level;
        DiningRoom room = TriangleItem.getRoom(level, held);
        if (room == null) {
            return List.of(Component.translatable("overlay.foodways.triangle.first"));
        }
        List<Component> lines = new ArrayList<>();
        Component problem;
        if (room.isComplete()) {
            BlockPos place = new BlockPlaceContext(minecraft.player, InteractionHand.MAIN_HAND, held, hit).getClickedPos();
            problem = room.contains(place) ? null : Component.translatable("message.foodways.room.outside");
            lines.add(TriangleItem.describe(room));
            lines.add(gray("overlay.foodways.triangle.hang", Component.keybind("key.use")));
        } else {
            DiningRoom picked = room.to(hit.getBlockPos());
            problem = TriangleItem.getProblem(level, picked);
            lines.add(Component.translatable("overlay.foodways.triangle.second"));
            lines.add(TriangleItem.describe(picked).copy().withStyle(ChatFormatting.GRAY));
        }
        if (problem != null) {
            lines.set(1, red(problem));
        }
        lines.add(gray("overlay.foodways.triangle.over", Component.keybind("key.sneak"), Component.keybind("key.use")));
        return lines;
    }

    // --- Outlines --------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void renderOutlines(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        ItemStack triangleItem = getHeld(minecraft.player, Feasts.TRIANGLE_ITEM.get());
        if (triangleItem.isEmpty() && getHeld(minecraft.player, Feasts.BEATER.get()).isEmpty()) {
            return;
        }
        Level level = minecraft.level;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);

        DiningRoom picked = TriangleItem.getRoom(level, triangleItem);
        if (picked != null) {
            boolean picking = !picked.isComplete() && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK;
            drawRoom(pose, buffers, picking ? picked.to(((BlockHitResult) minecraft.hitResult).getBlockPos()) : picked);
        }
        for (TriangleBlockEntity triangle : DiningRooms.getAll(level)) {
            if (triangle.getBlockPos().getCenter().distanceTo(camera) < SHOWN_WITHIN) {
                DiningRoom room = triangle.getRoom().orElseThrow();
                Seating seating = triangle.getSeating();
                drawRoom(pose, buffers, room);
                room.marks().forEach((pos, mark) -> drawMark(level, pose, buffers, pos, mark,
                        mark == Mark.CHAIR && seating.at(pos).filter(seat -> !seat.isGood()).isPresent() ? PROBLEM_COLOR : mark.getColor()));
            }
        }
        buffers.endBatch(RenderType.debugFilledBox());
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void drawRoom(PoseStack pose, MultiBufferSource buffers, DiningRoom room) {
        BoundingBox box = room.getBox();
        drawLines(pose, buffers, AABB.of(box).inflate(OUTSIDE), ROOM_COLOR);
    }

    private static void drawMark(Level level, PoseStack pose, MultiBufferSource buffers, BlockPos pos, Mark mark, int color) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(pos);
        if (mark == Mark.ENTRANCE) {
            // Like a mat on the floor
            box = new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + 0.06, box.maxZ);
        }
        box = box.inflate(OUTSIDE);
        VertexConsumer fill = buffers.getBuffer(RenderType.debugFilledBox());
        LevelRenderer.addChainedFilledBoxVertices(pose, fill, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                red(color), green(color), blue(color), FILL);
        drawLines(pose, buffers, box, color);
    }

    private static void drawLines(PoseStack pose, MultiBufferSource buffers, AABB box, int color) {
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, red(color), green(color), blue(color), 0.9F);
    }

    private static float red(int color) {
        return (color >> 16 & 0xFF) / 255F;
    }

    private static float green(int color) {
        return (color >> 8 & 0xFF) / 255F;
    }

    private static float blue(int color) {
        return (color & 0xFF) / 255F;
    }
}
