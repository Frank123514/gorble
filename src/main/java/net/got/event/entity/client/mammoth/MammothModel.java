package net.got.event.entity.client.mammoth;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Mammoth model built from got_mammoth_straight_legs.bbmodel (256x256 texture).
 *
 * <p>All cube sizes, box-UV offsets, and rest-pose world positions match the
 * Blockbench export; the hierarchy is rigged around real anatomical joints:
 * <ul>
 *   <li>{@code chassis} carries the body, shoulder hump, head, tail, and all four
 *       legs so the whole mammoth bobs, rolls, and lunges cohesively;</li>
 *   <li>{@code head} owns the ears, tusks, and the four-segment {@code trunk_a..d}
 *       chain, with each trunk segment pivoting at its upper joint;</li>
 *   <li>each straight column leg owns a lower {@code *_foot} pad joint at the ankle.</li>
 * </ul>
 */
public class MammothModel extends EntityModel<MammothRenderState> {

    /** Order MUST match the slot constants in {@link MammothAnimations}. */
    final ModelPart[] parts = new ModelPart[MammothAnimations.PART_COUNT];

    private final MammothAnimations animations = new MammothAnimations();

    public MammothModel(ModelPart root) {
        super(root);
        ModelPart chassis = root.getChild("chassis");
        ModelPart head = chassis.getChild("head");
        ModelPart trunkA = head.getChild("trunk_a");
        ModelPart trunkB = trunkA.getChild("trunk_b");
        ModelPart trunkC = trunkB.getChild("trunk_c");
        ModelPart trunkD = trunkC.getChild("trunk_d");

        parts[MammothAnimations.CHASSIS]  = chassis;
        parts[MammothAnimations.SHOULDER] = chassis.getChild("shoulder");
        parts[MammothAnimations.HEAD]     = head;
        parts[MammothAnimations.EAR_L]    = head.getChild("ear_left");
        parts[MammothAnimations.EAR_R]    = head.getChild("ear_right");
        parts[MammothAnimations.TAIL]     = chassis.getChild("tail");
        parts[MammothAnimations.TRUNK_A]  = trunkA;
        parts[MammothAnimations.TRUNK_B]  = trunkB;
        parts[MammothAnimations.TRUNK_C]  = trunkC;
        parts[MammothAnimations.TRUNK_D]  = trunkD;
        bindLeg(chassis, "front_left",  MammothAnimations.FL);
        bindLeg(chassis, "front_right", MammothAnimations.FR);
        bindLeg(chassis, "back_left",   MammothAnimations.BL);
        bindLeg(chassis, "back_right",  MammothAnimations.BR);
    }

    private void bindLeg(ModelPart chassis, String suffix, int slot) {
        ModelPart upper = chassis.getChild("leg_" + suffix);
        parts[slot] = upper;
        parts[slot + 1] = upper.getChild("leg_" + suffix + "_foot");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis", CubeListBuilder.create(),
                PartPose.offset(0.0F, 10.0F, 0.0F));

        chassis.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 35).addBox(-9.0F, -14.6393F, 3.6135F, 18.0F, 14.0F, 17.0F, new CubeDeformation(0.0F))
                        .texOffs(70, 35).addBox(-9.0F, -0.6393F, 3.6135F, 18.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 0).addBox(-10.0F, -16.6149F, -13.1245F, 20.0F, 17.0F, 18.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 66).addBox(-10.0F, 0.3851F, -13.1245F, 20.0F, 3.0F, 18.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        PartDefinition shoulder = chassis.addOrReplaceChild("shoulder", CubeListBuilder.create(),
                PartPose.offset(0.0F, -17.0F, -8.0F));

        shoulder.addOrReplaceChild("shoulder_r1",
                CubeListBuilder.create()
                        .texOffs(76, 56).addBox(-6.0F, -2.5F, -6.5F, 12.0F, 5.0F, 13.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.9416F, 1.9588F, -0.4363F, 0.0F, 0.0F));

        PartDefinition head = chassis.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0.0F, -14.0F, -17.0F));

        head.addOrReplaceChild("head_cube",
                CubeListBuilder.create()
                        .texOffs(76, 0).addBox(-7.0F, -7.0F, -6.0F, 14.0F, 14.0F, 12.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 0.9104F, 0.4298F, -0.1745F, 0.0F, 0.0F));

        PartDefinition earLeft = head.addOrReplaceChild("ear_left", CubeListBuilder.create(),
                PartPose.offset(6.8F, 0.0F, 0.5F));

        earLeft.addOrReplaceChild("ear_left_r1",
                CubeListBuilder.create()
                        .texOffs(22, 114).addBox(-2.0F, -3.5F, -0.5F, 4.0F, 7.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.2868F, 0.5805F, -0.0869F, -0.1771F, -0.1719F, 0.0306F));

        PartDefinition earRight = head.addOrReplaceChild("ear_right", CubeListBuilder.create(),
                PartPose.offset(-6.8F, 0.0F, 0.5F));

        earRight.addOrReplaceChild("ear_right_r1",
                CubeListBuilder.create()
                        .texOffs(74, 113).addBox(-2.0F, -3.5F, -0.5F, 4.0F, 7.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.2868F, 0.5805F, -0.0869F, -0.1771F, 0.1719F, -0.0306F));

        // Left tusk (4 segments mounted on head)
        head.addOrReplaceChild("tusk_left_a",
                CubeListBuilder.create()
                        .texOffs(24, 103).addBox(-2.5F, -3.5F, -2.0F, 5.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(5.3495F, 8.1424F, -2.7570F, -0.1902F, -0.1168F, -0.2592F));
        head.addOrReplaceChild("tusk_left_b",
                CubeListBuilder.create()
                        .texOffs(100, 82).addBox(-2.0F, -3.0F, -1.5F, 4.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(6.7719F, 13.4864F, -3.8141F, -0.1902F, -0.1168F, -0.2592F));
        head.addOrReplaceChild("tusk_left_c",
                CubeListBuilder.create()
                        .texOffs(88, 104).addBox(-1.5F, -4.0F, -1.0F, 3.0F, 8.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(8.0019F, 17.7159F, -6.9353F, -0.8787F, -0.2577F, 0.0465F));
        head.addOrReplaceChild("tusk_left_d",
                CubeListBuilder.create()
                        .texOffs(98, 112).addBox(-1.0F, -4.5F, -1.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(8.4731F, 19.3031F, -13.5381F, -1.6613F, 0.0899F, 0.0145F));

        // Right tusk (4 segments mounted on head)
        head.addOrReplaceChild("tusk_right_a",
                CubeListBuilder.create()
                        .texOffs(42, 103).addBox(-2.5F, -3.5F, -2.0F, 5.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-5.3495F, 8.1424F, -2.7570F, -0.1902F, 0.1168F, 0.2592F));
        head.addOrReplaceChild("tusk_right_b",
                CubeListBuilder.create()
                        .texOffs(74, 104).addBox(-2.0F, -3.0F, -1.5F, 4.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-6.7719F, 13.4864F, -3.8141F, -0.1902F, 0.1168F, 0.2592F));
        head.addOrReplaceChild("tusk_right_c",
                CubeListBuilder.create()
                        .texOffs(12, 105).addBox(-1.5F, -4.0F, -1.0F, 3.0F, 8.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.9053F, 17.7114F, -6.9608F, -0.8787F, 0.2577F, -0.0465F));
        head.addOrReplaceChild("tusk_right_d",
                CubeListBuilder.create()
                        .texOffs(106, 112).addBox(-1.0F, -4.5F, -1.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-8.4731F, 19.3031F, -13.5381F, -1.6613F, -0.0899F, -0.0145F));

        // 4-segment articulated trunk chain
        PartDefinition trunkA = head.addOrReplaceChild("trunk_a", CubeListBuilder.create(),
                PartPose.offset(0.0F, 8.1700F, -3.6800F));
        trunkA.addOrReplaceChild("trunk_a_r1",
                CubeListBuilder.create()
                        .texOffs(98, 100).addBox(-2.0F, -3.5F, -2.5F, 4.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.4202F, 0.2609F, -1.6197F, -0.3927F, 0.0F, 0.0F));

        PartDefinition trunkB = trunkA.addOrReplaceChild("trunk_b", CubeListBuilder.create(),
                PartPose.offset(0.0F, 3.3300F, -1.8200F));
        trunkB.addOrReplaceChild("trunk_b_r1",
                CubeListBuilder.create()
                        .texOffs(60, 104).addBox(-1.5F, -4.0F, -2.0F, 3.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.4202F, 1.9268F, -1.2056F, -0.1309F, 0.0F, 0.0F));

        PartDefinition trunkC = trunkB.addOrReplaceChild("trunk_c", CubeListBuilder.create(),
                PartPose.offset(0.0F, 5.0F, -1.2F));
        trunkC.addOrReplaceChild("trunk_c_r1",
                CubeListBuilder.create()
                        .texOffs(0, 105).addBox(-1.5F, -3.5F, -1.5F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.4202F, 2.9287F, -0.1941F, 0.1745F, 0.0F, 0.0F));

        PartDefinition trunkD = trunkC.addOrReplaceChild("trunk_d", CubeListBuilder.create(),
                PartPose.offset(0.0F, 5.5F, 0.2F));
        trunkD.addOrReplaceChild("trunk_d_r1",
                CubeListBuilder.create()
                        .texOffs(32, 114).addBox(-1.0F, -2.5F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.4202F, 1.9237F, 1.1366F, 0.6545F, 0.0F, 0.0F));

        PartDefinition tail = chassis.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offset(0.0F, -8.0F, 20.0F));
        tail.addOrReplaceChild("tail_r1",
                CubeListBuilder.create()
                        .texOffs(72, 92).addBox(-1.5F, -1.0F, -5.0F, 3.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.1806F, 0.4937F, 0.7600F, -1.2217F, 0.0F, 0.0F));

        // Straight column legs + ankle/foot pads
        PartDefinition legFrontLeft = chassis.addOrReplaceChild("leg_front_left",
                CubeListBuilder.create()
                        .texOffs(76, 74).addBox(-3.0F, -0.5872F, -3.0F, 6.0F, 12.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(6.0F, 0.5F, -9.2F));
        legFrontLeft.addOrReplaceChild("leg_front_left_foot",
                CubeListBuilder.create()
                        .texOffs(100, 26).addBox(-3.0F, 0.0028F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 11.41F, 0.0F));

        PartDefinition legFrontRight = chassis.addOrReplaceChild("leg_front_right",
                CubeListBuilder.create()
                        .texOffs(0, 87).addBox(-3.0F, -0.5872F, -3.0F, 6.0F, 12.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-6.0F, 0.5F, -9.2F));
        legFrontRight.addOrReplaceChild("leg_front_right_foot",
                CubeListBuilder.create()
                        .texOffs(100, 74).addBox(-3.0F, 0.0028F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 11.41F, 0.0F));

        PartDefinition legBackLeft = chassis.addOrReplaceChild("leg_back_left",
                CubeListBuilder.create()
                        .texOffs(24, 87).addBox(-3.0F, -0.4715F, -2.9979F, 6.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(4.5F, 2.5F, 15.22F));
        legBackLeft.addOrReplaceChild("leg_back_left_foot",
                CubeListBuilder.create()
                        .texOffs(76, 26).addBox(-3.0F, -0.0015F, -2.9979F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 9.53F, 0.0F));

        PartDefinition legBackRight = chassis.addOrReplaceChild("leg_back_right",
                CubeListBuilder.create()
                        .texOffs(48, 87).addBox(-3.0F, -0.6351F, -2.9992F, 6.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-4.5F, 2.5F, 15.09F));
        legBackRight.addOrReplaceChild("leg_back_right_foot",
                CubeListBuilder.create()
                        .texOffs(98, 92).addBox(-3.0F, 0.0049F, -2.9992F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 9.36F, 0.0F));

        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(MammothRenderState state) {
        animations.apply(this, state);
    }
}
