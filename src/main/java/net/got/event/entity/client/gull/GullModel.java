package net.got.event.entity.client.gull;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/**
 * Seagull model (ported from the Blockbench export, centred on x = 0).
 *
 * Animation is procedural, vanilla "pendulum swing" style: legs and wings are driven by
 * cos/sin of the walk position, so the swing is crisp and speed-matched with no keyframes.
 */
public class GullModel extends EntityModel<GullRenderState> {

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;
    private final ModelPart legLeft;
    private final ModelPart legRight;

    public GullModel(ModelPart root) {
        super(root);
        this.body      = root.getChild("body");
        this.head      = body.getChild("head");
        this.tail      = body.getChild("tail");
        this.wingLeft  = body.getChild("wing_left");
        this.wingRight = body.getChild("wing_right");
        this.legLeft   = body.getChild("leg_left");
        this.legRight  = body.getChild("leg_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Body pivot sits at the middle of the torso so roll / pitch look natural.
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-2.5F, -3.0F, -5.0F, 5.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 18.0F, 2.0F));

        // Wings hinge at the shoulder (top, inner edge) so they can flap outward.
        body.addOrReplaceChild("wing_left",
                CubeListBuilder.create().texOffs(0, 16)
                        .addBox(0.0F, 0.0F, 0.0F, 1.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)),
                PartPose.offset(2.5F, -3.0F, -4.0F));

        body.addOrReplaceChild("wing_right",
                CubeListBuilder.create().texOffs(26, 16)
                        .addBox(-1.0F, 0.0F, 0.0F, 1.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-2.5F, -3.0F, -4.0F));

        body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(30, 0).addBox(-1.5F, -3.7F, -1.2F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(14, 32).addBox(-1.0F, -3.0F, -4.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -3.3F, -4.8F));

        // Tail hinges at its front-top edge.
        body.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(0, 32)
                        .addBox(-1.5F, -1.0F, 0.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -2.0F, 5.0F));

        // Legs hinge at the hip (bottom of the torso); the flat foot swings with the leg.
        body.addOrReplaceChild("leg_left",
                CubeListBuilder.create()
                        .texOffs(24, 32).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(30, 10).addBox(-1.5F, 3.0F, -2.5F, 3.0F, 0.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(2.0F, 3.0F, -0.5F));

        body.addOrReplaceChild("leg_right",
                CubeListBuilder.create()
                        .texOffs(28, 32).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(30, 13).addBox(-1.5F, 3.0F, -2.5F, 3.0F, 0.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-2.0F, 3.0F, -0.5F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(GullRenderState s) {
        body.resetPose();
        head.resetPose();
        tail.resetPose();
        wingLeft.resetPose();
        wingRight.resetPose();
        legLeft.resetPose();
        legRight.resetPose();

        final float age   = s.ageInTicks;
        final float pos   = s.walkAnimationPos;
        final float speed = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);

        // Head tracking (always on, layered over the gait below).
        head.yRot += Mth.clamp(s.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(s.xRot, -35.0F, 35.0F) * Mth.DEG_TO_RAD;

        if (s.isFlying) {
            animateFlight(age);
        } else if (s.isInWater) {
            animateSwim(age, speed);
        } else {
            animateGround(age, pos, speed);
        }
    }

    /** Vanilla-style pendulum walk: legs swing in opposition, body dips and rolls on each step. */
    private void animateGround(float age, float pos, float speed) {
        float swing = pos * 0.6662F;

        legLeft.xRot  = Mth.cos(swing) * 1.4F * speed;
        legRight.xRot = Mth.cos(swing + Mth.PI) * 1.4F * speed;

        // Waddle roll + step dip.
        body.zRot = Mth.cos(swing) * 0.07F * speed;
        body.y   += Mth.abs(Mth.cos(swing)) * 0.8F * speed;

        // Pigeon-style head thrust on every footfall.
        head.z -= Mth.cos(swing * 2.0F) * 0.6F * speed;
        head.xRot += Mth.cos(swing * 2.0F) * 0.08F * speed;

        // Tail counter-swings.
        tail.xRot += Mth.cos(swing * 2.0F) * 0.12F * speed;
        tail.yRot += Mth.sin(swing) * 0.12F * speed;

        // Folded wings: resting hold + tiny bounce, plus a slow idle breathe.
        float fold = 0.06F + Mth.cos(swing * 2.0F) * 0.04F * speed
                + Mth.sin(age * 0.1F) * 0.02F * (1.0F - speed);
        wingLeft.zRot  = -fold;
        wingRight.zRot =  fold;

        body.y += Mth.sin(age * 0.08F) * 0.15F * (1.0F - speed);
    }

    /** Floating on the water: body sits low, feet paddle alternately. */
    private void animateSwim(float age, float speed) {
        float paddle = age * 0.5F;
        float amp = 0.35F + speed * 0.5F;

        legLeft.xRot  = Mth.cos(paddle) * amp;
        legRight.xRot = Mth.cos(paddle + Mth.PI) * amp;

        body.y += 1.5F + Mth.sin(age * 0.15F) * 0.25F;
        body.zRot = Mth.sin(age * 0.15F) * 0.03F;

        wingLeft.zRot  = -0.05F;
        wingRight.zRot =  0.05F;
        tail.xRot += 0.1F;
    }

    /** Strong sine flap with downstroke lift, tucked feet and a fanned tail. */
    private void animateFlight(float age) {
        float phase = age * 0.65F;
        float flap  = Mth.sin(phase);

        float angle = 0.55F + flap * 0.75F;
        wingLeft.zRot  = -angle;
        wingRight.zRot =  angle;
        // Wing tips sweep slightly forward on the downstroke.
        wingLeft.yRot  =  flap * 0.12F;
        wingRight.yRot = -flap * 0.12F;

        // Body rises on the downstroke and pitches with the beat.
        body.y    += Mth.cos(phase) * 0.6F;
        body.xRot  = -0.05F + Mth.cos(phase) * 0.06F;

        // Feet tucked back.
        legLeft.xRot  = 0.9F + Mth.sin(age * 0.3F) * 0.03F;
        legRight.xRot = 0.9F + Mth.sin(age * 0.3F + 1.0F) * 0.03F;

        tail.xRot += 0.1F - flap * 0.1F;
    }
}
