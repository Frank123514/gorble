package net.got.event.entity.client.direwolf;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Direwolf model, built from the Blockbench export (direwolf.bbmodel, 128x128 texture).
 *
 * Cube data and texture offsets are IDENTICAL to the export (checked cube-by-cube). What changed is the rig:
 *  - added a {@code chassis} part that everything hangs off, so the whole body can bob / pitch / lunge;
 *  - added a {@code neck} part (head swings from the chest, not from the middle of the skull);
 *  - the tail pivots at the rump instead of inside the body;
 *  - the jaw hinges at the back of the jaw instead of the middle of the snout;
 *  - shoulder / leg / lower(paw) pivots moved to real joints (they all sat at the root origin, which makes
 *    legs swing around the wrong point).
 * The root is still rolled 180 degrees on Z exactly like the export, so the existing texture layout is untouched.
 */
public class DirewolfModel extends EntityModel<DirewolfRenderState> {

    /** Order MUST match the slot constants in {@link DirewolfAnimations}. */
    final ModelPart[] parts = new ModelPart[DirewolfAnimations.PART_COUNT];

    private final DirewolfAnimations animations = new DirewolfAnimations();

    public DirewolfModel(ModelPart root) {
        super(root);
        ModelPart r = root.getChild("root");
        ModelPart chassis = r.getChild("chassis");
        ModelPart neck = chassis.getChild("neck");
        ModelPart head = neck.getChild("head");
        ModelPart snout = head.getChild("snout");

        parts[DirewolfAnimations.CHASSIS] = chassis;
        parts[DirewolfAnimations.NECK] = neck;
        parts[DirewolfAnimations.HEAD] = head;
        parts[DirewolfAnimations.JAW] = snout.getChild("jaw");
        parts[DirewolfAnimations.EAR_L] = head.getChild("ear_left");
        parts[DirewolfAnimations.EAR_R] = head.getChild("ear_right");
        parts[DirewolfAnimations.TAIL] = chassis.getChild("tail_a");
        bindLeg(chassis, "front_left", DirewolfAnimations.FL);
        bindLeg(chassis, "front_right", DirewolfAnimations.FR);
        bindLeg(chassis, "back_left", DirewolfAnimations.BL);
        bindLeg(chassis, "back_right", DirewolfAnimations.BR);
    }

    private void bindLeg(ModelPart chassis, String suffix, int slot) {
        ModelPart shoulder = chassis.getChild("shoulder_" + suffix);
        ModelPart leg = shoulder.getChild("leg_" + suffix);
        parts[slot] = shoulder;
        parts[slot + 1] = leg;
        parts[slot + 2] = leg.getChild("leg_" + suffix + "_lower");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, 0.0F, 0.0F, -3.1416F));

        PartDefinition chassis = root.addOrReplaceChild("chassis", CubeListBuilder.create(),
                PartPose.offset(0.0F, -8.0F, 3.0F));

        PartDefinition body = chassis.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 22).addBox(-5.5F, 1.5F, -7.8F, 11.0F, 14.0F, 9.0F)
                        .texOffs(38, 59).addBox(0.0F, -11.0F, -11.0F, 0.0F, 17.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, -3.0F, -3.0F, 1.5708F, 0.0F, 0.0F));

        PartDefinition body_r1 = body.addOrReplaceChild("body_r1", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-6.0F, 0.9962F, -4.5872F, 12.0F, 11.0F, 11.0F),
                PartPose.offsetAndRotation(0.0F, -5.0F, 3.0F, -1.4835F, 0.0F, 0.0F));

        PartDefinition neck = chassis.addOrReplaceChild("neck", CubeListBuilder.create(),
                PartPose.offset(0.0F, 1.0F, -11.5F));

        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(40, 22).addBox(-5.0F, -2.0F, -4.0F, 10.0F, 6.0F, 9.0F)
                        .texOffs(40, 37).addBox(-4.0F, -4.0F, -3.0F, 8.0F, 3.0F, 8.0F),
                PartPose.offset(0.0F, 0.5F, -4.5F));

        PartDefinition snout = head.addOrReplaceChild("snout", CubeListBuilder.create()
                        .texOffs(0, 64).addBox(-2.0F, -0.5F, -4.0F, 4.0F, 3.0F, 5.0F)
                        .texOffs(32, 60).addBox(-1.0F, 1.7F, -4.2F, 2.0F, 1.0F, 1.0F),
                PartPose.offset(0.0F, -0.5F, -5.0F));

        PartDefinition jaw = snout.addOrReplaceChild("jaw", CubeListBuilder.create(),
                PartPose.offset(0.0F, -0.7F, 2.8F));

        PartDefinition jaw_r1 = jaw.addOrReplaceChild("jaw_r1", CubeListBuilder.create()
                        .texOffs(60, 59).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 2.0F, 6.0F),
                PartPose.offsetAndRotation(1.0F, -0.5F, -4.0F, -0.1745F, 0.0F, 0.0F));

        PartDefinition ear_left = head.addOrReplaceChild("ear_left", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.5F, 4.5F, -2.0F, 0.0F, 0.0F, 0.3491F));

        PartDefinition ear_left_r1 = ear_left.addOrReplaceChild("ear_left_r1", CubeListBuilder.create()
                        .texOffs(72, 42).addBox(-1.6649F, -2.6219F, -0.5F, 3.0F, 4.0F, 1.0F),
                PartPose.offsetAndRotation(2.0F, 0.0F, 3.5F, -0.0844F, 0.0596F, -0.6439F));

        PartDefinition ear_right = head.addOrReplaceChild("ear_right", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.5F, 4.5F, -2.0F, 0.0F, 0.0F, -0.3491F));

        PartDefinition ear_right_r1 = ear_right.addOrReplaceChild("ear_right_r1", CubeListBuilder.create()
                        .texOffs(72, 67).addBox(-1.3351F, -2.6219F, -0.5F, 3.0F, 4.0F, 1.0F),
                PartPose.offsetAndRotation(-2.0F, 0.0F, 3.5F, -0.0844F, -0.0596F, 0.6439F));

        PartDefinition tail_a = chassis.addOrReplaceChild("tail_a", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 3.0F, 10.5F, -0.7854F, 0.0F, 0.0F));

        PartDefinition tail_a_r1 = tail_a.addOrReplaceChild("tail_a_r1", CubeListBuilder.create()
                        .texOffs(0, 45).addBox(-2.0F, -27.8635F, 10.6521F, 5.0F, 15.0F, 4.0F),
                PartPose.offsetAndRotation(-0.5F, 10.0607F, -14.7175F, -0.1745F, 0.0F, 0.0F));

        PartDefinition shoulder_front_left = chassis.addOrReplaceChild("shoulder_front_left", CubeListBuilder.create()
                        .texOffs(38, 48).addBox(-2.0F, -3.0F, -2.5F, 4.0F, 6.0F, 5.0F),
                PartPose.offset(4.5F, -4.0F, -9.5F));

        PartDefinition leg_front_left = shoulder_front_left.addOrReplaceChild("leg_front_left", CubeListBuilder.create()
                        .texOffs(66, 0).addBox(-1.5F, -8.4988F, -1.5083F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(0.0F, -1.8F, 0.2F));

        PartDefinition leg_front_left_lower = leg_front_left.addOrReplaceChild("leg_front_left_lower", CubeListBuilder.create()
                        .texOffs(0, 72).addBox(-1.5F, -1.0F, -2.9F, 3.0F, 1.0F, 4.0F),
                PartPose.offset(0.0F, -8.2F, 0.0F));

        PartDefinition shoulder_front_right = chassis.addOrReplaceChild("shoulder_front_right", CubeListBuilder.create()
                        .texOffs(56, 48).addBox(-2.0F, -3.0F, -2.5F, 4.0F, 6.0F, 5.0F),
                PartPose.offset(-4.5F, -4.0F, -9.5F));

        PartDefinition leg_front_right = shoulder_front_right.addOrReplaceChild("leg_front_right", CubeListBuilder.create()
                        .texOffs(60, 67).addBox(-1.5F, -8.4551F, -1.5073F, 3.0F, 9.0F, 3.0F),
                PartPose.offset(0.0F, -1.8F, 0.2F));

        PartDefinition leg_front_right_lower = leg_front_right.addOrReplaceChild("leg_front_right_lower", CubeListBuilder.create()
                        .texOffs(72, 37).addBox(-1.5F, -1.0F, -2.9F, 3.0F, 1.0F, 4.0F),
                PartPose.offset(0.0F, -8.2F, 0.0F));

        PartDefinition shoulder_back_left = chassis.addOrReplaceChild("shoulder_back_left", CubeListBuilder.create()
                        .texOffs(18, 45).addBox(-2.0F, -6.0347F, -3.003F, 4.0F, 9.0F, 6.0F),
                PartPose.offset(4.5F, -1.0F, 10.7F));

        PartDefinition leg_back_left = shoulder_back_left.addOrReplaceChild("leg_back_left", CubeListBuilder.create()
                        .texOffs(46, 59).addBox(-1.5F, -9.4052F, -2.0095F, 3.0F, 10.0F, 4.0F),
                PartPose.offset(0.0F, -4.0F, 2.4F));

        PartDefinition leg_back_left_lower = leg_back_left.addOrReplaceChild("leg_back_left_lower", CubeListBuilder.create()
                        .texOffs(62, 15).addBox(-1.5F, -1.0F, -3.4F, 3.0F, 1.0F, 5.0F),
                PartPose.offset(0.0F, -9.0F, 0.0F));

        PartDefinition shoulder_back_right = chassis.addOrReplaceChild("shoulder_back_right", CubeListBuilder.create()
                        .texOffs(46, 0).addBox(-2.0F, -6.0347F, -3.003F, 4.0F, 9.0F, 6.0F),
                PartPose.offset(-4.5F, -1.0F, 10.7F));

        PartDefinition leg_back_right = shoulder_back_right.addOrReplaceChild("leg_back_right", CubeListBuilder.create()
                        .texOffs(18, 60).addBox(-1.5F, -9.4052F, -2.2095F, 3.0F, 10.0F, 4.0F),
                PartPose.offset(0.0F, -4.0F, 2.4F));

        PartDefinition leg_back_right_lower = leg_back_right.addOrReplaceChild("leg_back_right_lower", CubeListBuilder.create()
                        .texOffs(46, 15).addBox(-1.5F, -1.0F, -3.4F, 3.0F, 1.0F, 5.0F),
                PartPose.offset(0.0F, -9.0F, 0.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(DirewolfRenderState state) {
        animations.apply(this, state);
    }
}
