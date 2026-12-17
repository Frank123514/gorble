package net.got.event.entity.client.giant;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/**
 * Giant model (ported from the Blockbench export: GotGiant.bbmodel, 256x256 texture).
 *
 * Joints are re-pivoted at the shoulders, hips and neck so limbs can swing, and the
 * feet are grouped with the leg they actually sit under. Animation is procedural,
 * vanilla "pendulum swing" style: cos of the walk position drives the legs and arms in
 * opposition, with body dip / roll / twist layered on top. One-shot moves (smash, roar,
 * mount, death) are blended over the locomotion pose.
 *
 * Sign conventions (model space): +xRot swings a hanging limb backwards, -xRot forwards;
 * for the right limbs +zRot is outward, for the left limbs -zRot is outward.
 */
public class GiantModel extends EntityModel<GiantRenderState> {

    private static final float ATTACK_TICKS = 18F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart armRight;
    private final ModelPart armLeft;
    private final ModelPart legRight;
    private final ModelPart legLeft;

    public GiantModel(ModelPart root) {
        super(root);
        this.body     = root.getChild("body");
        this.head     = body.getChild("head");
        this.armRight = body.getChild("arm_right");
        this.armLeft  = body.getChild("arm_left");
        this.legRight = root.getChild("leg_right");
        this.legLeft  = root.getChild("leg_left");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Body pivots at the hips (21 px above the ground) so the torso can lean and roll.
        // Upper chest, lower torso, a pelvis/loincloth block, and two flat plates on the back.
        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 28).addBox(-11.0F, -34.0F, -3.0F, 22.0F, 18.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 0).addBox(-12.0F, -16.0F, -4.0F, 24.0F, 17.0F, 11.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 55).addBox(-12.0F, 1.0F, -4.0F, 24.0F, 8.0F, 11.0F, new CubeDeformation(0.0F))   // pelvis
                        .texOffs(62, 28).addBox(4.0F, -32.0F, 6.0F, 0.0F, 21.0F, 4.0F, new CubeDeformation(0.0F))    // back plate
                        .texOffs(62, 28).mirror().addBox(-4.0F, -32.0F, 6.0F, 0.0F, 21.0F, 4.0F, new CubeDeformation(0.0F)), // back plate (mirrored)
                PartPose.offset(0.0F, 3.0F, 0.0F));

        // Head pivots at the neck. Skull + chin/jaw block, brow ridge and two flat tusks
        // all ride on the head so they follow every head animation.
        PartDefinition head = body.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(94, 17).addBox(-5.0F, -10.0F, -5.0F, 10.0F, 12.0F, 10.0F, new CubeDeformation(0.0F))
                        .texOffs(36, 74).addBox(-5.0F, 0.0F, -5.5F, 10.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))    // chin
                        .texOffs(36, 82).addBox(-5.0F, -1.0F, -5.5F, 10.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))   // brow
                        .texOffs(62, 74).addBox(-3.0F, 2.0F, -5.0F, 0.0F, 9.0F, 3.0F, new CubeDeformation(0.0F))     // tusk
                        .texOffs(94, 56).addBox(3.0F, 2.0F, -5.0F, 0.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)),     // tusk
                PartPose.offset(0.0F, -32.0F, -1.0F));

        head.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(94, 68)
                        .addBox(-1.0F, -5.0F, -1.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.5F, 0.0F, -4.7F, -0.0873F, 0.0F, 0.0F));

        // Ears flare outward 50 degrees; the right one uses the mirrored UV.
        head.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(36, 84)
                        .addBox(-1.0F, -2.0F, -1.0F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(5.0F, -5.0F, -0.5F, 0.0F, -0.8727F, 0.0F));

        head.addOrReplaceChild("ear_right",
                CubeListBuilder.create().texOffs(36, 84).mirror()
                        .addBox(-1.0F, -2.0F, -1.0F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-5.0F, -5.0F, -0.5F, 0.0F, 0.8727F, 0.0F));

        // Arms hang from the shoulders (52 px up). Each arm is 37 px long with a chunky
        // fist block wrapped around the bottom 9 px.
        body.addOrReplaceChild("arm_right",
                CubeListBuilder.create()
                        .texOffs(70, 44).addBox(-2.5F, -2.0F, -3.5F, 5.0F, 37.0F, 7.0F, new CubeDeformation(0.0F))
                        .texOffs(94, 39).addBox(-3.1F, 26.0F, -4.0F, 6.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-13.5F, -31.0F, 1.5F));

        body.addOrReplaceChild("arm_left",
                CubeListBuilder.create()
                        .texOffs(70, 0).addBox(-2.5F, -2.0F, -3.5F, 5.0F, 37.0F, 7.0F, new CubeDeformation(0.0F))
                        .texOffs(94, 39).mirror().addBox(-2.9F, 26.0F, -4.0F, 6.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(13.5F, -31.0F, 1.5F));

        // Legs hang from the hips; each foot is grouped with the leg it sits under.
        root.addOrReplaceChild("leg_right",
                CubeListBuilder.create()
                        .texOffs(0, 74).addBox(-4.5F, -1.0F, -4.5F, 9.0F, 20.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(72, 88).addBox(-4.5F, 19.0F, -9.5F, 9.0F, 2.0F, 15.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-6.5F, 3.0F, 1.5F));

        root.addOrReplaceChild("leg_left",
                CubeListBuilder.create()
                        .texOffs(36, 88).addBox(-4.5F, -1.0F, -4.5F, 9.0F, 20.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(94, 0).addBox(-4.5F, 19.0F, -9.5F, 9.0F, 2.0F, 15.0F, new CubeDeformation(0.0F)),
                PartPose.offset(6.5F, 3.0F, 1.5F));

        return LayerDefinition.create(mesh, 256, 256);
    }

    // ── Animation ─────────────────────────────────────────────────────────────

    @Override
    public void setupAnim(GiantRenderState s) {
        super.setupAnim(s);

        final float age = s.ageInTicks;
        final float spd = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);
        final boolean running = s.isSprinting || (s.isEnraged && spd > 0.15F);

        // Base layer
        if (s.isRiding) {
            ride(age, s.isMoving);
        } else {
            ground(age, s.walkAnimationPos, spd, running);
        }

        // One-shot layers, lowest priority first so the highest wins.
        float overlay = 0.0F;
        overlay = Math.max(overlay, mount(s.mountTime));
        overlay = Math.max(overlay, roar(s.roarTime, age));
        overlay = Math.max(overlay, attack(s.attackTime));
        if (s.isDeadOrDying) {
            overlay = Math.max(overlay, death(s.deathProgress, age));
        }

        // Head tracking on top (eased out while a one-shot owns the head).
        head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD * (1.0F - 0.7F * overlay);
        head.xRot += Mth.clamp(s.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * (1.0F - overlay);
    }

    /** Heavy pendulum walk / run with stomp dip, torso twist and weight-shift roll. */
    private void ground(float age, float pos, float spd, boolean running) {
        final float swing  = pos * (running ? 0.62F : 0.5F);
        final float c      = Mth.cos(swing);
        final float legAmp = running ? 1.25F : 0.95F;
        final float armAmp = running ? 1.05F : 0.70F;
        final float idle   = 1.0F - spd;

        // Legs swing in opposition; each arm swings against its own-side leg.
        legLeft.xRot  =  c * legAmp * spd;
        legRight.xRot = -c * legAmp * spd;
        armLeft.xRot  = -c * armAmp * spd;
        armRight.xRot =  c * armAmp * spd;

        // Arms hang slightly out, with a slow idle sway and a wider carry when running.
        final float rest = 0.07F + (running ? 0.08F * spd : 0.0F);
        armRight.zRot =  rest + Mth.sin(age * 0.09F) * 0.02F * idle;
        armLeft.zRot  = -rest - Mth.sin(age * 0.09F + 1.3F) * 0.02F * idle;

        // Torso: forward lean, shoulders twist against the hips, weight shift, and a dip
        // at full stride (inverted-pendulum stomp). Idle adds slow breathing.
        final float breathe = Mth.sin(age * 0.07F);
        body.xRot = 0.03F + (running ? 0.32F : 0.09F) * spd + breathe * 0.015F * idle;
        body.yRot = c * 0.10F * spd;
        body.zRot = c * 0.05F * spd;
        body.y   += Mth.abs(c) * (running ? 1.8F : 1.0F) * spd + breathe * 0.3F * idle;

        // Head: brutish forward hang, counter-stabilised against the torso, with a footfall nod.
        head.xRot = 0.12F - body.xRot * 0.6F + Mth.cos(swing * 2.0F) * 0.04F * spd;
        head.yRot = -body.yRot * 0.8F + Mth.sin(age * 0.03F) * 0.10F * idle;
        head.zRot = -body.zRot * 0.8F;
    }

    /** Seated on a mammoth: legs forward and splayed, hands forward, gentle rocking. */
    private void ride(float age, boolean moving) {
        legLeft.xRot  = -1.45F;
        legRight.xRot = -1.45F;
        legLeft.yRot  = -0.45F;
        legRight.yRot =  0.45F;

        armLeft.xRot  = -0.75F;
        armRight.xRot = -0.75F;
        armLeft.zRot  = -0.12F;
        armRight.zRot =  0.12F;

        if (moving) {
            final float bob = Mth.sin(age * 0.4F);
            body.y    += bob * 0.9F;
            body.zRot  = Mth.sin(age * 0.2F) * 0.05F;
            body.xRot  = 0.04F + Mth.cos(age * 0.4F) * 0.03F;
            armLeft.xRot  += Mth.sin(age * 0.4F + 0.8F) * 0.10F;
            armRight.xRot += Mth.sin(age * 0.4F + 2.4F) * 0.10F;
        } else {
            final float breathe = Mth.sin(age * 0.07F);
            body.y   += breathe * 0.3F;
            body.xRot = 0.02F + breathe * 0.015F;
        }
        head.xRot = 0.10F - body.xRot;
        head.zRot = -body.zRot * 0.8F;
    }

    /** Two-handed overhead smash: heave up, brief hang, fast slam, impact shake, recover. */
    private float attack(float t) {
        if (t < 0.0F || t >= ATTACK_TICKS) return 0.0F;

        final float wind = -2.8F, slamArm = -1.35F;
        float arm, torso, nod;
        if (t < 7.0F) {
            float k = easeOut(t / 7.0F);
            arm   = Mth.lerp(k, 0.0F, wind);
            torso = Mth.lerp(k, 0.0F, -0.25F);
            nod   = Mth.lerp(k, 0.0F, -0.30F);
        } else if (t < 9.5F) {
            arm = wind; torso = -0.25F; nod = -0.30F;
        } else {
            float k = easeIn((t - 9.5F) / 3.0F);
            arm   = Mth.lerp(k, wind, slamArm);
            torso = Mth.lerp(k, -0.25F, 0.50F);
            nod   = Mth.lerp(k, -0.30F, 0.30F);
        }

        final float w    = smooth(t / 2.5F) * (1.0F - smooth((t - 13.5F) / 4.5F));
        final float slam = smooth((t - 9.5F) / 3.0F);

        armRight.xRot = Mth.lerp(w, armRight.xRot, arm);
        armLeft.xRot  = Mth.lerp(w, armLeft.xRot,  arm);
        armRight.zRot = Mth.lerp(w, armRight.zRot,  0.10F);
        armLeft.zRot  = Mth.lerp(w, armLeft.zRot,  -0.10F);

        body.xRot = Mth.lerp(w, body.xRot, torso);
        body.yRot = Mth.lerp(w, body.yRot, 0.0F);
        body.zRot = Mth.lerp(w, body.zRot, 0.0F);
        head.xRot = Mth.lerp(w, head.xRot, nod);
        head.yRot = Mth.lerp(w, head.yRot, 0.0F);

        // Lunge into the slam.
        legLeft.xRot  = Mth.lerp(w, legLeft.xRot,  -0.30F * slam);
        legRight.xRot = Mth.lerp(w, legRight.xRot,  0.35F * slam);

        // Impact shudder.
        if (t >= 12.5F) {
            float d = t - 12.5F;
            body.y += Mth.sin(d * 2.4F) * (float) Math.exp(-d * 0.5F) * 1.6F * w;
        }
        return w;
    }

    /** Head thrown back, arms flung wide, chest quivering. */
    private float roar(float t, float age) {
        if (t < 0.0F) return 0.0F;
        final float env = smooth(t / 8.0F) * (1.0F - smooth((t - 42.0F) / 8.0F));
        if (env <= 0.0F) return 0.0F;

        final float quiver = Mth.sin(age * 1.5F) * 0.06F;
        armRight.xRot = Mth.lerp(env, armRight.xRot, -0.35F);
        armLeft.xRot  = Mth.lerp(env, armLeft.xRot,  -0.35F);
        armRight.zRot = Mth.lerp(env, armRight.zRot,  1.15F + quiver);
        armLeft.zRot  = Mth.lerp(env, armLeft.zRot,  -1.15F - quiver);

        head.xRot = Mth.lerp(env, head.xRot, -0.75F);
        head.yRot = Mth.lerp(env, head.yRot, Mth.sin(age * 1.7F) * 0.05F);
        body.xRot = Mth.lerp(env, body.xRot, -0.22F);
        body.yRot = Mth.lerp(env, body.yRot, 0.0F);
        body.zRot = Mth.lerp(env, body.zRot, Mth.sin(age * 1.9F) * 0.03F);
        body.y   += Mth.sin(age * 2.2F) * 0.4F * env;

        legLeft.xRot  = Mth.lerp(env, legLeft.xRot,  -0.10F);
        legRight.xRot = Mth.lerp(env, legRight.xRot,  0.10F);
        return env;
    }

    /** Hauling itself up: arms reach overhead alternately, legs step up, then settles into the saddle. */
    private float mount(float t) {
        if (t < 0.0F) return 0.0F;
        final float w = 1.0F - smooth((t - 16.0F) / 12.0F);
        if (w <= 0.0F) return 0.0F;

        final float a    = Mth.sin(t * 0.5F);
        final float step = Mth.sin(t * 0.45F);

        armRight.xRot = Mth.lerp(w, armRight.xRot, -2.3F + a * 0.45F);
        armLeft.xRot  = Mth.lerp(w, armLeft.xRot,  -2.3F - a * 0.45F);
        armRight.zRot = Mth.lerp(w, armRight.zRot,  0.10F);
        armLeft.zRot  = Mth.lerp(w, armLeft.zRot,  -0.10F);

        body.xRot = Mth.lerp(w, body.xRot, 0.30F);
        legLeft.xRot  = Mth.lerp(w, legLeft.xRot,  -0.9F * Math.max(0.0F, step));
        legRight.xRot = Mth.lerp(w, legRight.xRot, -0.9F * Math.max(0.0F, -step));
        legLeft.yRot  = Mth.lerp(w, legLeft.yRot,  0.0F);
        legRight.yRot = Mth.lerp(w, legRight.yRot, 0.0F);
        return w;
    }

    /** Limbs go slack: head and torso slump, arms fling out, legs buckle. */
    private float death(float p, float age) {
        final float e = easeOut(p);
        if (e <= 0.0F) return 0.0F;

        final float flail = Mth.sin(age * 0.9F) * 0.2F * p;
        armRight.xRot = Mth.lerp(e, armRight.xRot,  0.6F + flail);
        armLeft.xRot  = Mth.lerp(e, armLeft.xRot,   0.6F - flail);
        armRight.zRot = Mth.lerp(e, armRight.zRot,  0.95F);
        armLeft.zRot  = Mth.lerp(e, armLeft.zRot,  -0.95F);

        head.xRot = Mth.lerp(e, head.xRot, 0.85F);
        body.xRot = Mth.lerp(e, body.xRot, 0.35F);
        body.yRot = Mth.lerp(e, body.yRot, 0.0F);

        legLeft.xRot  = Mth.lerp(e, legLeft.xRot,  -0.45F);
        legRight.xRot = Mth.lerp(e, legRight.xRot,  0.40F);
        legLeft.zRot  = Mth.lerp(e, legLeft.zRot,  -0.15F);
        legRight.zRot = Mth.lerp(e, legRight.zRot,  0.15F);
        return e;
    }

    // ── Easing ────────────────────────────────────────────────────────────────

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float easeOut(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        float i = 1.0F - x;
        return 1.0F - i * i * i;
    }

    private static float easeIn(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * x;
    }
}
