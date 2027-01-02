package com.mcmodders.foodways.client;

import com.mcmodders.foodways.feast.GuestEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;

/** A villager like any other, but one that can sit on a chair. */
public class GuestRenderer extends MobRenderer<GuestEntity, GuestRenderer.Model> {

    private static final ResourceLocation SKIN = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final float SIZE = 0.9375F;

    public static class Model extends VillagerModel<GuestEntity> {

        /** How much of the robe is left above the seat. */
        private static final float SITTING_ROBE = 0.62F;
        private static final float SPREAD = 0.12F;

        private final ModelPart robe;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        private Model(ModelPart root) {
            super(root);
            robe = root.getChild("body").getChild("jacket");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override
        public void setupAnim(GuestEntity guest, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(guest, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            robe.yScale = guest.isSitting() ? SITTING_ROBE : 1;
            if (guest.isSitting()) {
                rightLeg.xRot = -(float) Math.PI / 2;
                leftLeg.xRot = -(float) Math.PI / 2;
                rightLeg.yRot = SPREAD;
                leftLeg.yRot = -SPREAD;
            }
        }
    }

    public GuestRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager"));
    }

    @Override
    public ResourceLocation getTextureLocation(GuestEntity guest) {
        return SKIN;
    }

    @Override
    protected void scale(GuestEntity guest, PoseStack pose, float partialTick) {
        pose.scale(SIZE, SIZE, SIZE);
    }
}
