package net.got.event.entity.client.stag;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Stag model built from got_stag_straight_legs.bbmodel (128x128 texture).
 *
 * <p>All cube dimensions, world rest positions, and box-UV offsets match the
 * Blockbench export; the hierarchy is rigged around real anatomical joints:
 * <ul>
 *   <li>{@code chassis} carries the body, neck, tail, and all four legs so the
 *       whole stag can bob, pitch, roll, or collapse coherently;</li>
 *   <li>{@code neck} pivots at the chest and owns {@code head}, which in turn
 *       owns {@code ear_left} and {@code ear_right};</li>
 *   <li>{@code tail} pivots at the rump instead of behind the body;</li>
 *   <li>each leg is a two-segment chain (hip/shoulder + knee/hock) pivoting at
 *       its actual joint center.</li>
 * </ul>
 */
public class StagModel extends EntityModel<StagRenderState> {

    /** Order MUST match the slot constants in {@link StagAnimations}. */
    final ModelPart[] parts = new ModelPart[StagAnimations.PART_COUNT];

    private final StagAnimations animations = new StagAnimations();

    public StagModel(ModelPart root) {
        super(root);
        ModelPart chassis = root.getChild("chassis");
        ModelPart neck = chassis.getChild("neck");
        ModelPart head = neck.getChild("head");

        parts[StagAnimations.CHASSIS] = chassis;
        parts[StagAnimations.NECK] = neck;
        parts[StagAnimations.HEAD] = head;
        parts[StagAnimations.EAR_L] = head.getChild("ear_left");
        parts[StagAnimations.EAR_R] = head.getChild("ear_right");
        parts[StagAnimations.TAIL] = chassis.getChild("tail");
        bindLeg(chassis, "front_left", StagAnimations.FL);
        bindLeg(chassis, "front_right", StagAnimations.FR);
        bindLeg(chassis, "back_left", StagAnimations.BL);
        bindLeg(chassis, "back_right", StagAnimations.BR);
    }

    private void bindLeg(ModelPart chassis, String suffix, int slot) {
        ModelPart upper = chassis.getChild("leg_" + suffix);
        parts[slot] = upper;
        parts[slot + 1] = upper.getChild("leg_" + suffix + "_lower");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis", CubeListBuilder.create(),
                PartPose.offset(-0.5F, 11.0F, 0.0F));

        chassis.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-4.5F, -6.7F, -11.0F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 0).addBox(-4.0F, -5.7339F, -3.1026F, 8.0F, 8.0F, 12.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        PartDefinition tail = chassis.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offset(0.0F, -5.0F, 8.6F));

        tail.addOrReplaceChild("tail_r1",
                CubeListBuilder.create()
                        .texOffs(24, 49).addBox(-1.0F, -1.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 1.2871F, 0.4096F, 0.2094F, 0.0F, 0.0F));

        PartDefinition neck = chassis.addOrReplaceChild("neck", CubeListBuilder.create(),
                PartPose.offset(0.0F, -4.0F, -7.0F));

        neck.addOrReplaceChild("neck_r1",
                CubeListBuilder.create()
                        .texOffs(36, 32).addBox(-2.0F, -4.5F, -2.5F, 4.0F, 9.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -2.7101F, -2.6487F, 0.0087F, 0.0F, 0.0F));

        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0.0F, -7.0F, -3.5F));

        head.addOrReplaceChild("head_r1",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-3.5F, -4.5F, 0.0F, 7.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-5.5683F, -5.7256F, 3.8536F, -0.1211F, 0.4978F, -0.3083F));

        head.addOrReplaceChild("head_r2",
                CubeListBuilder.create()
                        .texOffs(40, 9).addBox(-3.5F, -4.5F, 0.0F, 7.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(5.5683F, -5.7256F, 3.8536F, -0.1211F, -0.4978F, 0.3083F));

        head.addOrReplaceChild("head_r3",
                CubeListBuilder.create()
                        .texOffs(32, 38).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -1.6258F, -6.1146F));

        head.addOrReplaceChild("head_r5",
                CubeListBuilder.create()
                        .texOffs(54, 11).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -0.4224F, -4.8081F, 0.0087F, 0.0F, 0.0F));

        head.addOrReplaceChild("head_r6",
                CubeListBuilder.create()
                        .texOffs(36, 20).addBox(-2.0F, -2.5F, -3.5F, 4.0F, 5.0F, 7.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -1.0845F, 0.0597F, 0.0087F, 0.0F, 0.0F));

        PartDefinition earLeft = head.addOrReplaceChild("ear_left", CubeListBuilder.create(),
                PartPose.offset(2.1F, -2.8F, 1.3F));

        earLeft.addOrReplaceChild("ear_left_r1",
                CubeListBuilder.create()
                        .texOffs(24, 54).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.0011F, -0.4468F, -0.2877F, -0.1481F, -0.0067F, 0.8800F));

        PartDefinition earRight = head.addOrReplaceChild("ear_right", CubeListBuilder.create(),
                PartPose.offset(-2.1F, -2.8F, 1.3F));

        earRight.addOrReplaceChild("ear_right_r1",
                CubeListBuilder.create()
                        .texOffs(54, 17).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0011F, -0.4468F, -0.2877F, -0.1481F, 0.0067F, -0.8800F));

        PartDefinition legBackLeft = chassis.addOrReplaceChild("leg_back_left",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(-1.5F, -1.8879F, -2.5034F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offset(2.8F, 1.0F, 5.86F));

        legBackLeft.addOrReplaceChild("leg_back_left_lower",
                CubeListBuilder.create()
                        .texOffs(54, 0).addBox(-1.0F, -0.0031F, -1.5034F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 4.0F, 0.0F));

        PartDefinition legBackRight = chassis.addOrReplaceChild("leg_back_right",
                CubeListBuilder.create()
                        .texOffs(16, 38).addBox(-1.5F, -1.7335F, -2.5029F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-2.8F, 1.0F, 5.91F));

        legBackRight.addOrReplaceChild("leg_back_right_lower",
                CubeListBuilder.create()
                        .texOffs(54, 32).addBox(-1.0F, -0.0035F, -1.5029F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 4.0F, 0.0F));

        PartDefinition legFrontLeft = chassis.addOrReplaceChild("leg_front_left",
                CubeListBuilder.create()
                        .texOffs(32, 46).addBox(-1.5F, -1.2F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(2.8F, 1.0F, -7.8F));

        legFrontLeft.addOrReplaceChild("leg_front_left_lower",
                CubeListBuilder.create()
                        .texOffs(46, 46).addBox(-1.0F, -0.5F, -1.5F, 2.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 3.5F, 0.0F));

        PartDefinition legFrontRight = chassis.addOrReplaceChild("leg_front_right",
                CubeListBuilder.create()
                        .texOffs(10, 49).addBox(-1.5F, -0.7F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-2.8F, 1.5F, -7.8F));

        legFrontRight.addOrReplaceChild("leg_front_right_lower",
                CubeListBuilder.create()
                        .texOffs(0, 49).addBox(-1.0F, -0.5F, -1.5F, 2.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 3.0F, 0.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(StagRenderState state) {
        animations.apply(this, state);
    }
}
