package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.tree.Branch;
import com.mcmodders.kithplants.tree.LimbBlock;
import com.mcmodders.kithplants.tree.TreeBlockEntity;
import com.mcmodders.kithplants.tree.TreeKind;
import com.mcmodders.kithplants.tree.TreeLeavesBlock;
import com.mcmodders.kithplants.tree.TreeLooks;
import com.mcmodders.kithplants.tree.TreePart;
import com.mcmodders.kithplants.tree.TreeShape;
import com.mcmodders.kithplants.tree.TrunkBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * One block of a tree, drawn from what its root knows. A trunk is {@code trunk_} by its thickness, a branch has a
 * {@code limb} or a {@code stub} with leaves, flowers and fruit around it, and a graft is tied on with {@code tie}.
 */
public class TreeModel extends PlantModel {

    // Tints in the parts, 0 being the leaves
    static final int FRUIT_TINT = 1;

    private static final String FOLDER = "tree";
    /** One that is out of its burr. */
    private static final String NUT = "nut";
    private static final float NUT_SIZE = 0.42F;
    private static final int NUTS_BELOW = 5;
    private static final float ROASTED_SHARE = 0.6F;
    /** Which branch a limb or leaves belong to. */
    private static final ModelProperty<Integer> SLOT = new ModelProperty<>();
    private static final int THICKEST = 4;
    /** How big an unripe fruit is next to a ripe one. */
    private static final float UNRIPE_SIZE = 0.7F;
    private static final float TWIG_SLOPE = (float) Math.toRadians(25);
    /** How thick a limb is, by the strength of the trunk. */
    private static final float[] LIMB_SIZES = {0.6F, 0.75F, 1, 1.25F};

    TreeModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, FOLDER);
    }

    static Stream<ModelResourceLocation> parts() {
        List<String> parts = new ArrayList<>(List.of("tie", "tie_up"));
        for (TreeKind kind : TreeKind.values()) {
            for (int i = 1; i <= THICKEST; i++) {
                parts.add("trunk_" + i + "_" + kind.key());
            }
            for (String part : List.of("sapling_0", "sapling_1", "limb", "limb_up", "stub", "stub_up", "leaves", "flowers", "fruit", "fruit_unripe", "twig")) {
                parts.add(part + "_" + kind.key());
            }
        }
        parts.add(NUT);
        return parts.stream().map(name -> part(FOLDER, name));
    }

    /** What the root of the tree at this position knows, or null. */
    @Nullable
    private static TreeBlockEntity.View getView(BlockAndTintGetter level, @Nullable BlockPos root) {
        return root == null ? null : level.getModelData(root).get(TreeBlockEntity.VIEW);
    }

    /** The branch that this block belongs to, or null. */
    @Nullable
    static Branch getBranch(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof TreePart part)) {
            return null;
        }
        BlockPos root = part.getRoot(level, pos, state);
        BlockPos limb = part.getLimb(pos, state);
        TreeBlockEntity.View view = getView(level, root);
        int slot = view == null || limb == null ? -1 : TreeShape.findSlot(view.slots(), limb.subtract(root));
        return slot < 0 || slot >= view.branches().size() ? null : view.branches().get(slot);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        TreePart part = (TreePart) state.getBlock();
        BlockPos root = part.getRoot(level, pos, state);
        TreeBlockEntity.View view = getView(level, root);
        if (view == null) {
            return data;
        }
        BlockPos limb = part.getLimb(pos, state);
        return ModelData.builder().with(TreeBlockEntity.VIEW, view)
                .with(SLOT, limb == null ? -1 : TreeShape.findSlot(view.slots(), limb.subtract(root))).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        TreeBlockEntity.View view = data.get(TreeBlockEntity.VIEW);
        if (state == null || side != null || view == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        if (state.is(KithPlants.TREE_TRUNK)) {
            int thickness = state.getValue(TrunkBlock.THICKNESS);
            add(quads, (thickness == 0 ? "sapling_" + Math.min(view.grown(), 1) : "trunk_" + thickness) + "_" + view.kind().key(),
                    new Matrix4f(), random, 0);
            return quads;
        }
        Integer slot = data.get(SLOT);
        if (slot == null || slot < 0 || slot >= view.branches().size()) {
            return quads;
        }
        Branch branch = view.branches().get(slot);
        String kind = "_" + branch.kind().key();
        Direction facing = state.getValue(LimbBlock.FACING);
        Matrix4f turned = facing == Direction.UP ? new Matrix4f() : around(getTurn(facing));
        if (state.is(KithPlants.TREE_LIMB)) {
            String up = facing == Direction.UP ? "_up" : "";
            float size = LIMB_SIZES[view.strength()];
            Matrix4f wood = new Matrix4f(turned).translate(0.5F, 0.5F, 0.5F)
                    .scale(up.isEmpty() ? 1 : size, up.isEmpty() ? size : 1, size).translate(-0.5F, -0.5F, -0.5F);
            add(quads, (branch.isStub() ? "stub" : "limb") + up + kind, wood, random, 0);
            if (branch.grafted()) {
                add(quads, "tie" + up, wood, random, 0);
            }
            if (branch.isStub()) {
                return quads;
            }
        }
        add(quads, "leaves" + kind, new Matrix4f(), random, 0);
        if (branch.isGrown() && branch.fruit() == Branch.IN_FLOWER) {
            add(quads, "flowers" + kind, new Matrix4f(), random, 0);
        }
        if (state.is(KithPlants.TREE_LEAVES) && branch.isGrown() && branch.fruit() >= Branch.UNRIPE) {
            addFruit(quads, view, slot, branch, facing, state.getValue(TreeLeavesBlock.PART), turned, random);
        }
        return quads;
    }

    /** As many as will be picked, each under its own leaves. */
    private void addFruit(List<BakedQuad> quads, TreeBlockEntity.View view, int slot, Branch branch, Direction facing, int part, Matrix4f turned, RandomSource random) {
        int fruit = TreeShape.getFruit(facing, part);
        if (fruit < 0 || fruit >= TreeLooks.fruits(branch.strain(), view.off())) {
            return;
        }
        boolean ripe = branch.fruit() == Branch.RIPE;
        float size = TreeLooks.scale(branch.strain().looks()) * (ripe ? 1 : UNRIPE_SIZE);
        Vec3 point = TreeShape.getHangingPoint(facing, part);
        // Not all in the middle of their block
        long roll = view.seed() >> (slot * 3 + fruit * 2);
        float x = facing == Direction.UP ? 0 : ((roll & 3) - 1.5F) / 8;
        float z = facing == Direction.UP ? 0 : (((roll >> 2) & 3) - 1.5F) / 8;
        // The parts hang from the top of a block
        Matrix4f matrix = new Matrix4f(turned).translate(0.5F + (float) point.x + x, (float) point.y, 0.5F + (float) point.z + z)
                .scale(size).translate(-0.5F, -1, -0.5F);
        add(quads, (ripe ? "fruit_" : "fruit_unripe_") + branch.kind().key(), matrix, random, 0);
        if (facing == Direction.UP) {
            // There are no leaves above these, so a twig reaches out to them
            Matrix4f twig = new Matrix4f().translate(0.5F + (float) point.x, (float) point.y, 0.5F + (float) point.z)
                    .rotateY((float) Math.atan2(point.z, -point.x)).rotateZ(TWIG_SLOPE)
                    .scale(size).translate(-0.5F, -0.5F, -0.5F);
            add(quads, "twig_" + branch.kind().key(), twig, random, 0);
        }
    }

    /** Counterclockwise from the east, which is the way the parts point. */
    private static int getTurn(Direction facing) {
        return switch (facing) {
            case NORTH -> 1;
            case WEST -> 2;
            case SOUTH -> 3;
            default -> 0;
        };
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutoutMipped());
    }

    /** Leaves and trunks are shaded like Minecraft's own. */
    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        return TriState.DEFAULT;
    }

    /** A handful of chestnuts in an oven, which get darker as they roast. */
    static void renderRoast(ItemStack nuts, float roasted, PoseStack pose, MultiBufferSource buffers, int light) {
        Looks looks = TreeLooks.of(nuts, TreeKind.CHESTNUT).looks();
        int color = GarlicLooks.roast(TreeLooks.fruitColor(TreeKind.CHESTNUT, looks), Math.min(roasted, 1) * ROASTED_SHARE);
        float size = TreeLooks.scale(looks);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(part(FOLDER, NUT));
        List<BakedQuad> quads = model.getQuads(null, null, RandomSource.create(), ModelData.EMPTY, null);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.scale(size, size, size);
        for (int i = 0; i < nuts.getCount(); i++) {
            // A ring of them on the floor, and the others on top
            boolean top = i >= NUTS_BELOW;
            float around = top ? i * 120 + 20 : i * 360F / NUTS_BELOW;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(around));
            pose.translate(top ? 0.06F : 0.115F, top ? 0.075F : 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(i * 137));
            pose.scale(NUT_SIZE, NUT_SIZE, NUT_SIZE);
            pose.translate(-0.5F, 0, -0.5F);
            for (BakedQuad quad : quads) {
                int tint = quad.isTinted() ? color : 0xFFFFFFFF;
                buffer.putBulkData(pose.last(), quad, FastColor.ARGB32.red(tint) / 255F, FastColor.ARGB32.green(tint) / 255F,
                        FastColor.ARGB32.blue(tint) / 255F, 1, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
        pose.popPose();
    }
}
