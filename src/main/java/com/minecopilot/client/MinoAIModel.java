package com.minecopilot.client;

import com.minecopilot.MineCopilot;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Modelo de 21 cubos exportado de mino_ai.bbmodel. */
public class MinoAIModel<T extends Entity> extends HierarchicalModel<T> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(MineCopilot.MOD_ID, "mino_ai"), "main"
    );

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    public MinoAIModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.leftArm = this.body.getChild("left_arm");
        this.rightArm = this.body.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();

        PartDefinition body = root.addOrReplaceChild("body",
            CubeListBuilder.create()
                .texOffs(28, 16).addBox(-3.0F, -2.0F, -2.0F, 6.0F, 2.0F, 4.0F) // torso_waist
                .texOffs(0, 16).addBox(-4.0F, -7.0F, -3.0F, 8.0F, 5.0F, 6.0F) // torso_upper
                .texOffs(28, 22).addBox(-2.0F, -6.0F, -4.0F, 4.0F, 3.0F, 1.0F) // chest_core_frame
                .texOffs(48, 16).addBox(-3.0F, -7.0F, 3.0F, 6.0F, 4.0F, 2.0F) // backpack
                .texOffs(36, 6).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 1.0F, 4.0F) // neck
            , PartPose.offset(0.0F, 19.0F, 0.0F));

        PartDefinition head = body.addOrReplaceChild("head",
            CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.0F, -7.0F, -4.0F, 10.0F, 7.0F, 8.0F) // head_main
                .texOffs(36, 0).addBox(-1.0F, -8.0F, -5.0F, 2.0F, 2.0F, 1.0F) // head_gem
                .texOffs(42, 0).addBox(-6.0F, -5.0F, -1.5F, 1.0F, 3.0F, 3.0F) // ear_pod_l
                .texOffs(42, 0).addBox(5.0F, -5.0F, -1.5F, 1.0F, 3.0F, 3.0F) // ear_pod_r
                .texOffs(50, 0).addBox(-5.0F, -9.0F, -1.0F, 1.0F, 2.0F, 2.0F) // crest_base_l
                .texOffs(50, 0).addBox(4.0F, -9.0F, -1.0F, 1.0F, 2.0F, 2.0F) // crest_base_r
                .texOffs(56, 0).addBox(-6.0F, -10.0F, 0.0F, 1.0F, 2.0F, 1.0F) // crest_tip_l
                .texOffs(56, 0).addBox(5.0F, -10.0F, 0.0F, 1.0F, 2.0F, 1.0F) // crest_tip_r
            , PartPose.offset(0.0F, -8.0F, 0.0F));

        PartDefinition left_arm = body.addOrReplaceChild("left_arm",
            CubeListBuilder.create()
                .texOffs(0, 28).addBox(-2.0F, -1.0F, -2.0F, 3.0F, 2.0F, 4.0F) // shoulder_l
                .texOffs(28, 28).addBox(-1.5F, 1.0F, -1.0F, 2.0F, 6.0F, 2.0F) // arm_l
            , PartPose.offset(-5.0F, -6.0F, 0.0F));

        PartDefinition right_arm = body.addOrReplaceChild("right_arm",
            CubeListBuilder.create()
                .texOffs(14, 28).addBox(-1.0F, -1.0F, -2.0F, 3.0F, 2.0F, 4.0F) // shoulder_r
                .texOffs(36, 28).addBox(-0.5F, 1.0F, -1.0F, 2.0F, 6.0F, 2.0F) // arm_r
            , PartPose.offset(5.0F, -6.0F, 0.0F));

        PartDefinition left_leg = root.addOrReplaceChild("left_leg",
            CubeListBuilder.create()
                .texOffs(0, 36).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F) // leg_l
                .texOffs(24, 36).addBox(-1.5F, 4.0F, -2.5F, 3.0F, 1.0F, 4.0F) // foot_l
            , PartPose.offset(-2.0F, 19.0F, 0.0F));

        PartDefinition right_leg = root.addOrReplaceChild("right_leg",
            CubeListBuilder.create()
                .texOffs(12, 36).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F) // leg_r
                .texOffs(38, 36).addBox(-1.5F, 4.0F, -2.5F, 3.0F, 1.0F, 4.0F) // foot_r
            , PartPose.offset(2.0F, 19.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float netHeadPitch) {
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = netHeadPitch * Mth.DEG_TO_RAD;
        float stride = Mth.cos(limbSwing * 0.6662F) * limbSwingAmount;
        leftLeg.xRot = stride;
        rightLeg.xRot = -stride;
        leftArm.xRot = -stride * 0.8F;
        rightArm.xRot = stride * 0.8F;
    }
}
