package net.got.event.entity.client.direwolf;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

import java.util.function.DoubleUnaryOperator;

/**
 * Animations for the blocky direwolf model. Bones: body (root of everything), mane, head, snout, jaw,
 * ear_left, ear_right, tail, leg_front_left, leg_front_right, leg_back_left, leg_back_right.
 *
 * Rotation notes (model space, y is down, the wolf faces -z): +X rotation tips the front DOWN and swings
 * legs BACKWARD, -X lifts the nose and swings legs FORWARD. Angles are in degrees, positions in model units.
 */
public final class DirewolfAnimations {

    private DirewolfAnimations() {}

    // ---------- helpers ----------
    private static final DoubleUnaryOperator ZERO = t -> 0.0;
    private static final int STEPS = 8;

    private static DoubleUnaryOperator sin(double amp, double phase, double offset) {
        return t -> offset + amp * Math.sin(t + phase);
    }

    private static DoubleUnaryOperator sin(double amp, double phase) {
        return sin(amp, phase, 0.0);
    }

    /** Smooth looping rotation channel sampled from sine functions of the cycle angle. */
    private static AnimationChannel rot(float length, DoubleUnaryOperator x, DoubleUnaryOperator y, DoubleUnaryOperator z) {
        Keyframe[] frames = new Keyframe[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double t = Math.PI * 2.0 * i / STEPS;
            frames[i] = new Keyframe(length * i / STEPS,
                    KeyframeAnimations.degreeVec((float) x.applyAsDouble(t), (float) y.applyAsDouble(t), (float) z.applyAsDouble(t)),
                    AnimationChannel.Interpolations.LINEAR);
        }
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }

    /** Smooth looping position channel. */
    private static AnimationChannel pos(float length, DoubleUnaryOperator x, DoubleUnaryOperator y, DoubleUnaryOperator z) {
        Keyframe[] frames = new Keyframe[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double t = Math.PI * 2.0 * i / STEPS;
            frames[i] = new Keyframe(length * i / STEPS,
                    KeyframeAnimations.posVec((float) x.applyAsDouble(t), (float) y.applyAsDouble(t), (float) z.applyAsDouble(t)),
                    AnimationChannel.Interpolations.LINEAR);
        }
        return new AnimationChannel(AnimationChannel.Targets.POSITION, frames);
    }

    private static Keyframe r(float t, float x, float y, float z) {
        return new Keyframe(t, KeyframeAnimations.degreeVec(x, y, z), AnimationChannel.Interpolations.LINEAR);
    }

    private static Keyframe p(float t, float x, float y, float z) {
        return new Keyframe(t, KeyframeAnimations.posVec(x, y, z), AnimationChannel.Interpolations.LINEAR);
    }

    private static AnimationChannel rotKeys(Keyframe... k) {
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, k);
    }

    private static AnimationChannel posKeys(Keyframe... k) {
        return new AnimationChannel(AnimationChannel.Targets.POSITION, k);
    }

    // ---------- IDLE: slow breathing, head looking around, ear flicks, lazy tail ----------
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(4.0F).looping()
            .addAnimation("body", pos(4.0F, ZERO, sin(0.25, 0), ZERO))
            .addAnimation("head", rot(4.0F, sin(2.0, 0.5), sin(10.0, 0), ZERO))
            .addAnimation("jaw", rot(4.0F, sin(1.5, 0, 1.5), ZERO, ZERO))
            .addAnimation("ear_left", rot(4.0F, ZERO, ZERO, sin(4.0, 1.0)))
            .addAnimation("ear_right", rot(4.0F, ZERO, ZERO, sin(4.0, 3.0)))
            .addAnimation("tail", rot(4.0F, sin(3.0, 0), sin(8.0, 0), ZERO))
            .build();

    // ---------- HOWL: head thrown back, jaw open, chest lifted ----------
    public static final AnimationDefinition HOWL = AnimationDefinition.Builder.withLength(4.0F).looping()
            .addAnimation("body", rotKeys(r(0.0F, 0, 0, 0), r(0.8F, -8, 0, 0), r(3.2F, -8, 0, 0), r(4.0F, 0, 0, 0)))
            .addAnimation("head", rotKeys(r(0.0F, 0, 0, 0), r(0.8F, -50, 0, 0), r(3.2F, -50, 0, 0), r(4.0F, 0, 0, 0)))
            .addAnimation("jaw", rotKeys(r(0.0F, 0, 0, 0), r(0.8F, 28, 0, 0), r(1.6F, 22, 0, 0), r(2.4F, 28, 0, 0),
                    r(3.2F, 22, 0, 0), r(4.0F, 0, 0, 0)))
            .addAnimation("tail", rotKeys(r(0.0F, 0, 0, 0), r(0.8F, 10, 0, 0), r(3.2F, 10, 0, 0), r(4.0F, 0, 0, 0)))
            .build();

    // ---------- WALK: diagonal pairs, gentle bob and sway ----------
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("leg_front_left", rot(1.0F, sin(28, 0), ZERO, ZERO))
            .addAnimation("leg_back_right", rot(1.0F, sin(28, 0), ZERO, ZERO))
            .addAnimation("leg_front_right", rot(1.0F, sin(28, Math.PI), ZERO, ZERO))
            .addAnimation("leg_back_left", rot(1.0F, sin(28, Math.PI), ZERO, ZERO))
            .addAnimation("body", rot(1.0F, ZERO, sin(1.5, 0), sin(1.0, 0)))
            .addAnimation("head", rot(1.0F, sin(2.0, Math.PI / 2, 3.0), sin(2.0, Math.PI), ZERO))
            .addAnimation("tail", rot(1.0F, sin(4.0, 0, -5.0), sin(10.0, Math.PI / 2), ZERO))
            .build();

    // ---------- RUN: fast gallop, front pair and back pair bound together ----------
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(0.6F).looping()
            .addAnimation("leg_front_left", rot(0.6F, sin(48, 0), ZERO, ZERO))
            .addAnimation("leg_front_right", rot(0.6F, sin(48, 0.35), ZERO, ZERO))
            .addAnimation("leg_back_left", rot(0.6F, sin(48, Math.PI + 0.3), ZERO, ZERO))
            .addAnimation("leg_back_right", rot(0.6F, sin(48, Math.PI + 0.65), ZERO, ZERO))
            .addAnimation("body", rot(0.6F, sin(6.0, Math.PI / 2), ZERO, ZERO))
            .addAnimation("body", pos(0.6F, ZERO, sin(1.0, Math.PI), ZERO))
            .addAnimation("head", rot(0.6F, sin(4.0, Math.PI, 8.0), ZERO, ZERO))
            .addAnimation("jaw", rot(0.6F, sin(4.0, 0, 6.0), ZERO, ZERO))
            .addAnimation("ear_left", rot(0.6F, sin(5.0, 0), ZERO, sin(6.0, 0)))
            .addAnimation("ear_right", rot(0.6F, sin(5.0, 0), ZERO, sin(6.0, Math.PI)))
            .addAnimation("tail", rot(0.6F, sin(6.0, 0, -38.0), sin(6.0, 0), ZERO))
            .build();

    // ---------- ATTACK: crouch, lunge with open jaw, snap, recover (one shot, 1.4815s) ----------
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(1.4815F)
            .addAnimation("body", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 7, 0, 0), r(0.5F, -10, 0, 0), r(0.8F, -4, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("body", posKeys(p(0.0F, 0, 0, 0), p(0.3F, 0, 1.5F, 0.5F), p(0.5F, 0, -0.5F, -3.5F), p(0.8F, 0, 0, -2.0F), p(1.1F, 0, 0, 0), p(1.4815F, 0, 0, 0)))
            .addAnimation("head", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, -12, 0, 0), r(0.5F, 12, 0, 0), r(0.65F, 22, 0, 0), r(1.1F, 4, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("jaw", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 6, 0, 0), r(0.5F, 42, 0, 0), r(0.65F, 0, 0, 0), r(0.85F, 28, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("ear_left", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 0, 0, -18), r(1.1F, 0, 0, -10), r(1.4815F, 0, 0, 0)))
            .addAnimation("ear_right", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 0, 0, 18), r(1.1F, 0, 0, 10), r(1.4815F, 0, 0, 0)))
            .addAnimation("leg_front_left", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 12, 0, 0), r(0.5F, -55, 0, 0), r(0.8F, -20, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("leg_front_right", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 12, 0, 0), r(0.55F, -50, 0, 0), r(0.85F, -18, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("leg_back_left", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, -14, 0, 0), r(0.5F, 28, 0, 0), r(0.8F, 8, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("leg_back_right", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, -14, 0, 0), r(0.5F, 28, 0, 0), r(0.8F, 8, 0, 0), r(1.1F, 0, 0, 0), r(1.4815F, 0, 0, 0)))
            .addAnimation("tail", rotKeys(r(0.0F, 0, 0, 0), r(0.3F, 0, 0, 0), r(0.5F, -30, 0, 0), r(1.1F, -10, 0, 0), r(1.4815F, 0, 0, 0)))
            .build();

    // ---------- SIT: front up on straight legs, haunches down with folded back legs ----------
    public static final AnimationDefinition SIT = AnimationDefinition.Builder.withLength(3.0F).looping()
            .addAnimation("body", rot(3.0F, sin(0.8, 0, -30.0), ZERO, ZERO))
            .addAnimation("body", pos(3.0F, ZERO, sin(0.15, 0, 6.0), ZERO))
            .addAnimation("leg_front_left", rot(3.0F, sin(0.0, 0, 30.0), ZERO, ZERO))
            .addAnimation("leg_front_right", rot(3.0F, sin(0.0, 0, 30.0), ZERO, ZERO))
            .addAnimation("leg_front_left", pos(3.0F, ZERO, sin(0.0, 0, -2.5), ZERO))
            .addAnimation("leg_front_right", pos(3.0F, ZERO, sin(0.0, 0, -2.5), ZERO))
            .addAnimation("leg_back_left", rot(3.0F, sin(0.0, 0, -58.0), ZERO, sin(0.0, 0, -8.0)))
            .addAnimation("leg_back_right", rot(3.0F, sin(0.0, 0, -58.0), ZERO, sin(0.0, 0, 8.0)))
            .addAnimation("leg_back_left", pos(3.0F, ZERO, sin(0.0, 0, 3.5), ZERO))
            .addAnimation("leg_back_right", pos(3.0F, ZERO, sin(0.0, 0, 3.5), ZERO))
            .addAnimation("head", rot(3.0F, sin(2.0, 0.5, 28.0), sin(10.0, 0), ZERO))
            .addAnimation("ear_left", rot(3.0F, ZERO, ZERO, sin(4.0, 1.0)))
            .addAnimation("ear_right", rot(3.0F, ZERO, ZERO, sin(4.0, 3.0)))
            .addAnimation("tail", rot(3.0F, sin(0.0, 0, -15.0), sin(14.0, 0), ZERO))
            .build();

    // ---------- DEATH: head droops, legs go limp. (The vanilla renderer already tips the mob onto its side.) ----------
    public static final AnimationDefinition DEATH = AnimationDefinition.Builder.withLength(1.5F)
            .addAnimation("head", rotKeys(r(0.0F, 0, 0, 0), r(0.6F, 18, 0, 6), r(1.5F, 24, 0, 8)))
            .addAnimation("jaw", rotKeys(r(0.0F, 0, 0, 0), r(0.6F, 18, 0, 0), r(1.5F, 22, 0, 0)))
            .addAnimation("ear_left", rotKeys(r(0.0F, 0, 0, 0), r(1.5F, 0, 0, -25)))
            .addAnimation("ear_right", rotKeys(r(0.0F, 0, 0, 0), r(1.5F, 0, 0, 25)))
            .addAnimation("tail", rotKeys(r(0.0F, 0, 0, 0), r(1.5F, 25, 0, 0)))
            .addAnimation("leg_front_left", rotKeys(r(0.0F, 0, 0, 0), r(0.4F, -25, 0, 0), r(1.5F, -10, 0, 0)))
            .addAnimation("leg_front_right", rotKeys(r(0.0F, 0, 0, 0), r(0.4F, -20, 0, 0), r(1.5F, -8, 0, 0)))
            .addAnimation("leg_back_left", rotKeys(r(0.0F, 0, 0, 0), r(0.4F, 20, 0, 0), r(1.5F, 10, 0, 0)))
            .addAnimation("leg_back_right", rotKeys(r(0.0F, 0, 0, 0), r(0.4F, 25, 0, 0), r(1.5F, 12, 0, 0)))
            .build();
}
