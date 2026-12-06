package net.got.event.entity.client.brownbear;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Brown bear model. Cube sizes, texture offsets (128x128), and rest-pose world positions are
 * identical to the original model; parts are organized around anatomical joint pivots so
 * procedural locomotion, rearing, and swipe attacks articulate cleanly without detached limbs.
 */
public class BrownBearModel extends EntityModel<BrownBearRenderState> {

    /** Order MUST match the slot constants in {@link BrownBearAnimations}. */
    final ModelPart[] parts = new ModelPart[BrownBearAnimations.PART_COUNT];

    private final BrownBearAnimations animations = new BrownBearAnimations();

    public BrownBearModel(ModelPart root) {
        super(root);
        ModelPart chassis = root.getChild("chassis");
        ModelPart neck = chassis.getChild("neck");
        ModelPart head = neck.getChild("head");

        parts[BrownBearAnimations.CHASSIS] = chassis;
        parts[BrownBearAnimations.NECK]    = neck;
        parts[BrownBearAnimations.HEAD]    = head;
        parts[BrownBearAnimations.JAW]     = head.getChild("jaw");
        parts[BrownBearAnimations.EAR_L]   = head.getChild("ear_left");
        parts[BrownBearAnimations.EAR_R]   = head.getChild("ear_right");
        parts[BrownBearAnimations.TAIL]    = chassis.getChild("tail");
        bindLeg(chassis, "front_left",  BrownBearAnimations.FL);
        bindLeg(chassis, "front_right", BrownBearAnimations.FR);
        bindLeg(chassis, "back_left",   BrownBearAnimations.BL);
        bindLeg(chassis, "back_right",  BrownBearAnimations.BR);
    }

    private void bindLeg(ModelPart chassis, String suffix, int slot) {
        ModelPart upper = chassis.getChild("leg_" + suffix);
        parts[slot] = upper;
        parts[slot + 1] = upper.getChild("leg_" + suffix + "_lower");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition chassis = partdefinition.addOrReplaceChild("chassis", CubeListBuilder.create(),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        PartDefinition body = chassis.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        body.addOrReplaceChild("body_1",
                CubeListBuilder.create().texOffs(0, 21).addBox(-6.0F, -4.5F, -5.0F, 12.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, -3.5F, 1.5708F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -5.0F, -5.5F, 12.0F, 10.0F, 11.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.0F, 4.0F, 1.5708F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_torso_r1",
                CubeListBuilder.create().texOffs(0, 40).addBox(-6.0F, -5.0F, -4.5F, 12.0F, 10.0F, 9.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.5206F, 11.8020F, 1.4399F, 0.0F, 0.0F));

        PartDefinition neck = chassis.addOrReplaceChild("neck", CubeListBuilder.create(),
                PartPose.offset(0.0F, -0.5F, -7.5F));
        neck.addOrReplaceChild("neck_lower_r1",
                CubeListBuilder.create().texOffs(44, 33).addBox(-3.0F, -1.0F, -2.5F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.9931F, -2.2523F, -0.2618F, 0.0F, 0.0F));
        neck.addOrReplaceChild("neck_upper_r1",
                CubeListBuilder.create().texOffs(44, 21).addBox(-3.0F, -3.5F, -2.5F, 6.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -0.2438F, -1.8871F, 0.2182F, 0.0F, 0.0F));

        PartDefinition head = neck.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(46, 19).addBox(-1.0F, -0.2F, -8.2F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, -4.0F));

        head.addOrReplaceChild("head_r1",
                CubeListBuilder.create().texOffs(42, 40).addBox(-3.5F, -3.5F, -3.0F, 7.0F, 7.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.4459F, -1.6158F, 0.0873F, 0.0F, 0.0F));
        head.addOrReplaceChild("snout_r1",
                CubeListBuilder.create().texOffs(46, 12).addBox(-2.5F, -1.5F, -2.0F, 5.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 1.1179F, -5.8913F, 0.2182F, 0.0F, 0.0F));

        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(),
                PartPose.offset(0.0F, 2.3F, -3.3F));
        jaw.addOrReplaceChild("jaw_r1",
                CubeListBuilder.create().texOffs(64, 12).addBox(-2.5F, -1.0F, -2.0F, 5.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.3351F, -1.9561F, 0.1309F, 0.0F, 0.0F));

        PartDefinition earRight = head.addOrReplaceChild("ear_right", CubeListBuilder.create(),
                PartPose.offset(-3.5F, -2.7F, -0.5F));
        earRight.addOrReplaceChild("ear_right_r1",
                CubeListBuilder.create().texOffs(36, 59).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -0.2973F, 0.0811F, 0.0873F, 0.0F, 0.0F));

        PartDefinition earLeft = head.addOrReplaceChild("ear_left", CubeListBuilder.create(),
                PartPose.offset(3.75F, -2.7F, -0.5F));
        earLeft.addOrReplaceChild("ear_left_r1",
                CubeListBuilder.create().texOffs(36, 62).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.0025F, -0.3187F, -0.0725F, 0.0873F, 0.0F, 0.0F));

        PartDefinition tail = chassis.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offset(0.0F, -1.5F, 16.5F));
        tail.addOrReplaceChild("tail_r1",
                CubeListBuilder.create().texOffs(50, 65).addBox(-1.0F, -1.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.0796F, 0.5170F, 0.4568F, 0.2618F, 0.0F, 0.0F));

        // Front right leg
        PartDefinition legFrontRight = chassis.addOrReplaceChild("leg_front_right", CubeListBuilder.create(),
                PartPose.offset(-5.0F, 0.5F, -5.9F));
        legFrontRight.addOrReplaceChild("leg_front_right_upper_r1",
                CubeListBuilder.create().texOffs(18, 59).addBox(-2.0F, -3.5F, -2.5F, 4.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 1.6746F, -0.0508F, 0.0873F, 0.0F, 0.0F));

        PartDefinition legFrontRightLower = legFrontRight.addOrReplaceChild("leg_front_right_lower",
                CubeListBuilder.create()
                        .texOffs(66, 28).addBox(-1.5F, 5.5F, -2.8F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 5.0F, 0.1F));
        legFrontRightLower.addOrReplaceChild("leg_front_right_lower_r1",
                CubeListBuilder.create().texOffs(36, 65).addBox(-1.5F, -3.5F, -2.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.4109F, -0.0398F, -0.0873F, 0.0F, 0.0F));

        // Front left leg
        PartDefinition legFrontLeft = chassis.addOrReplaceChild("leg_front_left", CubeListBuilder.create(),
                PartPose.offset(5.0F, 0.5F, -5.9F));
        legFrontLeft.addOrReplaceChild("leg_front_left_upper_r1",
                CubeListBuilder.create().texOffs(0, 59).addBox(-2.0F, -3.5F, -2.5F, 4.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.0166F, 0.0095F, 0.0873F, 0.0F, 0.0F));

        PartDefinition legFrontLeftLower = legFrontLeft.addOrReplaceChild("leg_front_left_lower",
                CubeListBuilder.create()
                        .texOffs(66, 33).addBox(-1.5F, 5.4815F, -2.7691F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 5.0F, 0.1F));
        legFrontLeftLower.addOrReplaceChild("leg_front_left_lower_r1",
                CubeListBuilder.create().texOffs(66, 0).addBox(-1.5F, -3.5F, -2.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.3924F, -0.0089F, -0.0873F, 0.0F, 0.0F));

        // Back right leg
        PartDefinition legBackRight = chassis.addOrReplaceChild("leg_back_right", CubeListBuilder.create(),
                PartPose.offset(-4.5F, 0.5F, 13.5F));
        legBackRight.addOrReplaceChild("leg_back_right_upper_r1",
                CubeListBuilder.create().texOffs(46, 0).addBox(-2.5F, -3.5F, -2.5F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.0682F, -0.0179F, -0.1309F, 0.0F, 0.0F));

        PartDefinition legBackRightLower = legBackRight.addOrReplaceChild("leg_back_right_lower",
                CubeListBuilder.create()
                        .texOffs(66, 23).addBox(-2.0F, 5.5F, -2.2F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 5.0F, -0.3F));
        legBackRightLower.addOrReplaceChild("leg_back_right_lower_r1",
                CubeListBuilder.create().texOffs(62, 64).addBox(-2.0F, -3.5F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.5853F, 0.0474F, 0.0873F, 0.0F, 0.0F));

        // Back left leg
        PartDefinition legBackLeft = chassis.addOrReplaceChild("leg_back_left", CubeListBuilder.create(),
                PartPose.offset(4.5F, 0.5F, 13.5F));
        legBackLeft.addOrReplaceChild("leg_back_left_upper_r1",
                CubeListBuilder.create().texOffs(42, 53).addBox(-2.5F, -3.5F, -2.5F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 1.1293F, 0.2162F, -0.1309F, 0.0F, 0.0F));

        PartDefinition legBackLeftLower = legBackLeft.addOrReplaceChild("leg_back_left_lower",
                CubeListBuilder.create()
                        .texOffs(66, 18).addBox(-2.0F, 5.4582F, -2.0812F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 5.0F, -0.2F));
        legBackLeftLower.addOrReplaceChild("leg_back_left_lower_r1",
                CubeListBuilder.create().texOffs(62, 53).addBox(-2.0F, -3.5F, -2.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 2.5435F, 0.1662F, 0.0873F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override
    public void setupAnim(BrownBearRenderState renderState) {
        animations.apply(this, renderState);
    }
}
