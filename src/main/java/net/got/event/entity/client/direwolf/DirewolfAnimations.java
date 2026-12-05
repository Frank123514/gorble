package net.got.event.entity.client.direwolf;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * Procedural animation for the direwolf (replaces the old keyframe AnimationDefinitions).
 *
 * <h3>Why procedural?</h3>
 * Walk/run are classic vanilla-style pendulum swings driven by a gait phase that is tied to the distance
 * the wolf actually travelled, so the feet don't skate. Sit / howl / leap / death are blended in on top
 * with smooth weights supplied by {@link DirewolfRenderState}.
 *
 * <h3>Axis conventions (IMPORTANT)</h3>
 * Your Blockbench export hangs everything off a {@code root} that is rolled 180 degrees on Z, so every
 * part below it lives in a flipped frame. In that frame:
 * <ul>
 *   <li>+xRot : nose / front of the part tips UP. On a leg this swings the foot FORWARD.</li>
 *   <li>+yRot : turns toward the wolf's left.</li>
 *   <li>+zRot : rolls the wolf's right side up.</li>
 *   <li>+y    : up.   -z : forward.</li>
 * </ul>
 * Every pose in this class is written in those terms (they were checked with a stick-figure render of the
 * real cube data before being ported here).
 *
 * Part pose slots are additive on top of the rest pose set in {@link DirewolfModel#createBodyLayer()}.
 */
public final class DirewolfAnimations {

    // ---- part slots (order must match DirewolfModel.parts) ----
    static final int CHASSIS = 0, NECK = 1, HEAD = 2, JAW = 3, EAR_L = 4, EAR_R = 5, TAIL = 6;
    /** Each leg = 3 slots: +0 shoulder/hip, +1 leg, +2 lower (paw). */
    static final int FL = 7, FR = 10, BL = 13, BR = 16;
    static final int PART_COUNT = 19;

    private static final float PI = (float) Math.PI;

    // chassis rotates around its own pivot; this is where that pivot sits (root-local) so we can pitch the
    // body around the front shoulders instead (keeps the forepaws planted for sit / howl).
    private static final float CHASSIS_Y = -8.0F, CHASSIS_Z = 3.0F;
    private static final float FRONT_SHOULDER_Y = -12.0F, FRONT_SHOULDER_Z = -6.5F;

    private static final float SIT_PITCH = 0.45F;

    /** Total length of the death animation in ticks (matches vanilla's 20 tick death). */
    private static final float DEATH_TICKS = 20.0F;

    // ------------------------------------------------------------------------------------------------
    // A pose = 6 floats per part: x, y, z, xRot, yRot, zRot (all additive)
    // ------------------------------------------------------------------------------------------------
    static final class Pose {
        final float[] v = new float[PART_COUNT * 6];

        void clear() { Arrays.fill(v, 0.0F); }
        void rx(int p, float a) { v[p * 6 + 3] += a; }
        void ry(int p, float a) { v[p * 6 + 4] += a; }
        void rz(int p, float a) { v[p * 6 + 5] += a; }
        void mv(int p, float x, float y, float z) { v[p * 6] += x; v[p * 6 + 1] += y; v[p * 6 + 2] += z; }

        void scale(float k) { for (int i = 0; i < v.length; i++) v[i] *= k; }
        void add(Pose o, float k) { for (int i = 0; i < v.length; i++) v[i] += o.v[i] * k; }
        void copyFrom(Pose o) { System.arraycopy(o.v, 0, v, 0, v.length); }
        /** this = lerp(this, o, t) */
        void mix(Pose o, float t) { for (int i = 0; i < v.length; i++) v[i] += (o.v[i] - v[i]) * t; }

        /** Pitch the whole chassis about a point (qy, qz) in root space instead of its own pivot. */
        void pitchAbout(float theta, float qy, float qz) {
            float vy = qy - CHASSIS_Y, vz = qz - CHASSIS_Z;
            float c = Mth.cos(theta), s = Mth.sin(theta);
            mv(CHASSIS, 0.0F, vy - (vy * c - vz * s), vz - (vy * s + vz * c));
            rx(CHASSIS, theta);
        }
    }

    private final Pose idle = new Pose();
    private final Pose walk = new Pose();
    private final Pose run = new Pose();
    private final Pose pose = new Pose();
    private final Pose layer = new Pose();

    private static float sstep(float a, float b, float v) {
        float t = Mth.clamp((v - a) / (b - a), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    // ------------------------------------------------------------------------------------------------
    // Entry point
    // ------------------------------------------------------------------------------------------------
    public void apply(DirewolfModel model, DirewolfRenderState s) {
        for (ModelPart part : model.parts) {
            part.resetPose();
        }

        float amt = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);

        // 1) locomotion (idle fades out as the wolf starts moving)
        buildIdle(idle, s.ageInTicks);
        buildWalk(walk, s.gaitPhase, amt);
        buildRun(run, s.gaitPhase, amt);
        walk.mix(run, s.runBlend);
        pose.copyFrom(idle);
        pose.scale(1.0F - 0.7F * amt);
        pose.add(walk, 1.0F);

        // 2) leaping attack: loco is suppressed while the wolf is airborne, then the leap is layered on
        if (s.attackProgress >= 0.0F) {
            float env = buildAttack(layer, s.attackProgress);
            pose.scale(1.0F - 0.85F * env);
            pose.add(layer, 1.0F);
        }

        // 3) sit / howl / death replace the pose by weight
        if (s.sitAmount > 0.001F) {
            buildSit(layer, s.ageInTicks);
            pose.mix(layer, s.sitAmount);
        }
        if (s.howlAmount > 0.001F) {
            buildHowl(layer, s.howlTime);
            pose.mix(layer, s.howlAmount);
        }
        float deathK = 0.0F;
        if (s.deathTime > 0.0F) {
            float d = Mth.clamp(s.deathTime / DEATH_TICKS, 0.0F, 1.0F);
            buildDeath(layer, d, s.ageInTicks);
            deathK = sstep(0.0F, 0.12F, d);
            pose.mix(layer, deathK);
        }

        // 4) vanilla-style head tracking (+yRot turns LEFT here, vanilla netHeadYaw+ turns RIGHT -> negate)
        float track = (1.0F - s.howlAmount) * (1.0F - deathK);
        float yaw = -Mth.clamp(s.yRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * track;
        float pitch = -Mth.clamp(s.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * track;
        pose.ry(NECK, yaw * 0.35F);
        pose.ry(HEAD, yaw * 0.65F);
        pose.rx(NECK, pitch * 0.35F);
        pose.rx(HEAD, pitch * 0.65F);

        // 5) write to the model
        for (int i = 0; i < PART_COUNT; i++) {
            ModelPart p = model.parts[i];
            int o = i * 6;
            p.x += pose.v[o];
            p.y += pose.v[o + 1];
            p.z += pose.v[o + 2];
            p.xRot += pose.v[o + 3];
            p.yRot += pose.v[o + 4];
            p.zRot += pose.v[o + 5];
        }
    }

    // ------------------------------------------------------------------------------------------------
    // IDLE: breathing, slow look-around, ear flicks, lazy tail
    // ------------------------------------------------------------------------------------------------
    private static void buildIdle(Pose P, float a) {
        P.clear();
        P.mv(CHASSIS, 0.0F, Mth.sin(a * 0.09F) * 0.22F, 0.0F);
        P.rx(NECK, Mth.sin(a * 0.09F + 0.6F) * 0.025F);
        P.ry(HEAD, Mth.sin(a * 0.031F) * 0.30F);
        P.rx(HEAD, Mth.sin(a * 0.047F + 1.0F) * 0.05F);
        P.rx(JAW, -(0.03F + 0.03F * Mth.sin(a * 0.09F)));
        float fl = Mth.sin(a * 0.11F);
        float fr = Mth.sin(a * 0.11F + 2.3F);
        P.rz(EAR_L, 0.35F * pow8(Math.max(0.0F, fl)));
        P.rz(EAR_R, -0.35F * pow8(Math.max(0.0F, fr)));
        P.ry(TAIL, Mth.sin(a * 0.065F) * 0.28F);
        P.rx(TAIL, Mth.sin(a * 0.05F) * 0.04F);
        P.rx(FL, Mth.sin(a * 0.09F + FL) * 0.01F);
        P.rx(FR, Mth.sin(a * 0.09F + FR) * 0.01F);
        P.rx(BL, Mth.sin(a * 0.09F + BL) * 0.01F);
        P.rx(BR, Mth.sin(a * 0.09F + BR) * 0.01F);
    }

    private static float pow8(float x) {
        float x2 = x * x, x4 = x2 * x2;
        return x4 * x4;
    }

    // ------------------------------------------------------------------------------------------------
    // WALK: diagonal trot. Hip swings, leg lags behind it, paw flexes - a three-segment pendulum.
    // ------------------------------------------------------------------------------------------------
    private static void leg(Pose P, int base, float f, float ph, float shA, float lgA, float loA, float lag,
                            float amt, float pawFollow) {
        float sh = Mth.cos(f + ph) * shA * amt;
        float lg = Mth.cos(f + ph - lag) * lgA * amt;
        P.rx(base, sh);
        P.rx(base + 1, lg);
        P.rx(base + 2, -(sh + lg) * pawFollow + Mth.sin(f + ph - lag - 0.5F) * loA * amt);
    }

    private static void buildWalk(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F, 0.34F, 0.24F, 0.30F, 0.8F, amt, 0.75F);
        leg(P, BR, f, 0.0F, 0.38F, 0.26F, 0.32F, 0.9F, amt, 0.75F);
        leg(P, FR, f, PI, 0.34F, 0.24F, 0.30F, 0.8F, amt, 0.75F);
        leg(P, BL, f, PI, 0.38F, 0.26F, 0.32F, 0.9F, amt, 0.75F);

        P.mv(CHASSIS, 0.0F, Mth.cos(2.0F * f) * 0.30F * amt - 0.4F * amt, 0.0F);
        P.rx(CHASSIS, Mth.sin(f) * 0.025F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.03F * amt);
        P.rx(NECK, -Mth.sin(f) * 0.025F * amt);
        P.rx(HEAD, -Mth.cos(2.0F * f) * 0.03F * amt);
        P.ry(TAIL, Mth.sin(f) * 0.30F * amt);
        P.rx(TAIL, -0.10F * amt);
        P.rz(EAR_L, Mth.sin(2.0F * f) * 0.06F * amt);
        P.rz(EAR_R, -Mth.sin(2.0F * f) * 0.06F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // RUN: gallop. Forelegs reach together, hind legs drive together half a cycle later, spine rocks,
    // tail streams, ears pin back.
    // ------------------------------------------------------------------------------------------------
    private static void buildRun(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F, 0.62F, 0.34F, 0.45F, 0.9F, amt, 0.70F);
        leg(P, FR, f, 0.35F, 0.62F, 0.34F, 0.45F, 0.9F, amt, 0.70F);
        leg(P, BL, f, PI * 0.85F, 0.70F, 0.38F, 0.50F, 1.0F, amt, 0.70F);
        leg(P, BR, f, PI * 0.85F + 0.35F, 0.70F, 0.38F, 0.50F, 1.0F, amt, 0.70F);

        float bound = Mth.sin(f + 0.9F);
        P.mv(CHASSIS, 0.0F, (-0.6F + bound * 0.9F) * amt, 0.0F);
        P.rx(CHASSIS, -bound * 0.07F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.02F * amt);
        P.rx(NECK, bound * 0.08F * amt - 0.06F * amt);
        P.rx(HEAD, -0.04F * amt + bound * 0.04F * amt);
        P.rx(TAIL, -0.55F * amt);
        P.ry(TAIL, Mth.sin(f * 2.0F) * 0.10F * amt);
        P.rx(EAR_L, 0.45F * amt);
        P.rx(EAR_R, 0.45F * amt);
        P.rx(JAW, -0.12F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // SIT: body levered up around the shoulders, forelegs plumb, haunches folded forward, tail on the floor
    // ------------------------------------------------------------------------------------------------
    private static void buildSit(Pose P, float a) {
        P.clear();
        P.pitchAbout(SIT_PITCH, FRONT_SHOULDER_Y, FRONT_SHOULDER_Z);
        P.rx(FL, -SIT_PITCH * 0.9F);
        P.rx(FL + 1, -SIT_PITCH * 0.1F);
        P.rx(FR, -SIT_PITCH * 0.9F);
        P.rx(FR + 1, -SIT_PITCH * 0.1F);
        for (int b : new int[]{BL, BR}) {
            P.rx(b, 0.90F);
            P.rx(b + 1, 0.30F);
            P.rx(b + 2, -0.60F);
        }
        P.rx(NECK, -0.25F);
        P.rx(HEAD, -0.10F);
        P.rx(TAIL, -0.58F);
        P.mv(CHASSIS, 0.0F, Mth.sin(a * 0.09F) * 0.12F, 0.0F);
        P.ry(HEAD, Mth.sin(a * 0.031F) * 0.30F);
        P.rx(JAW, -(0.03F + 0.03F * Mth.sin(a * 0.09F)));
        P.rz(EAR_L, 0.35F * pow8(Math.max(0.0F, Mth.sin(a * 0.11F))));
        P.rz(EAR_R, -0.35F * pow8(Math.max(0.0F, Mth.sin(a * 0.11F + 2.3F))));
        P.ry(TAIL, Mth.sin(a * 0.065F) * 0.25F);
    }

    // ------------------------------------------------------------------------------------------------
    // HOWL: feet planted, neck and head thrown up, jaw working, ears back, tail drooped
    // ------------------------------------------------------------------------------------------------
    private static void buildHowl(Pose P, float t) {
        P.clear();
        P.rx(FL, -0.10F); P.rx(FL + 2, 0.10F);
        P.rx(FR, -0.10F); P.rx(FR + 2, 0.10F);
        P.rx(BL, 0.05F);
        P.rx(BR, 0.05F);
        P.rx(NECK, 0.50F);
        P.rx(HEAD, 0.78F + Mth.sin(t * 0.35F) * 0.03F);
        P.ry(HEAD, Mth.sin(t * 0.22F) * 0.05F);
        P.rx(JAW, -(0.30F + 0.10F * (0.5F + 0.5F * Mth.sin(t * 0.5F))));
        P.rx(TAIL, 0.35F);
        P.ry(TAIL, Mth.sin(t * 0.3F) * 0.10F);
        P.rx(EAR_L, 0.35F);
        P.rx(EAR_R, 0.35F);
        P.mv(CHASSIS, 0.0F, Mth.sin(t * 0.35F) * 0.10F, 0.0F);
    }

    // ------------------------------------------------------------------------------------------------
    // LEAP ATTACK, u = 0..1: coil -> spring -> bite -> thrust -> land.
    // Returns how much of the loco pose should be suppressed (0..1).
    // ------------------------------------------------------------------------------------------------
    private static float buildAttack(Pose P, float u) {
        P.clear();
        float coil = sstep(0.0F, 0.18F, u) * (1.0F - sstep(0.22F, 0.38F, u));
        float lunge = sstep(0.18F, 0.40F, u) * (1.0F - sstep(0.58F, 1.0F, u));
        float arc = Mth.sin(Mth.clamp((u - 0.18F) / 0.62F, 0.0F, 1.0F) * PI);
        float bite = sstep(0.22F, 0.38F, u) * (1.0F - sstep(0.52F, 0.58F, u));
        float thrust = sstep(0.44F, 0.54F, u) * (1.0F - sstep(0.60F, 0.80F, u));

        // coil: sink onto the haunches, gather the forelegs, head low, tail cocked, ears flat
        P.mv(CHASSIS, 0.0F, -1.4F * coil, 0.0F);
        P.rx(CHASSIS, -0.10F * coil);
        for (int b : new int[]{BL, BR}) {
            P.rx(b, -0.55F * coil); P.rx(b + 1, 0.70F * coil); P.rx(b + 2, -0.30F * coil);
        }
        for (int b : new int[]{FL, FR}) {
            P.rx(b, -0.35F * coil); P.rx(b + 1, 0.35F * coil);
        }
        P.rx(NECK, -0.25F * coil);
        P.rx(HEAD, -0.15F * coil);
        P.rx(TAIL, -0.30F * coil);
        P.rx(EAR_L, 0.40F * coil);
        P.rx(EAR_R, 0.40F * coil);

        // lunge: whole body flies forward on an arc, forelegs reach, hind legs trail
        P.mv(CHASSIS, 0.0F, 3.2F * arc, -5.0F * lunge);
        P.rx(CHASSIS, 0.22F * lunge);
        for (int b : new int[]{FL, FR}) {
            P.rx(b, 1.25F * lunge); P.rx(b + 1, 0.45F * lunge); P.rx(b + 2, 0.25F * lunge);
        }
        for (int b : new int[]{BL, BR}) {
            P.rx(b, -1.05F * lunge); P.rx(b + 1, -0.50F * lunge); P.rx(b + 2, 0.55F * lunge);
        }
        P.rx(NECK, 0.18F * lunge);
        P.rx(HEAD, 0.12F * lunge);
        P.rx(JAW, -0.80F * bite);            // jaw gapes then SNAPS shut (fast falloff in `bite`)
        P.rx(NECK, -0.30F * thrust);         // head thrusts down into the target
        P.rx(HEAD, -0.25F * thrust);
        P.rx(TAIL, -0.55F * lunge);
        P.rx(EAR_L, 0.45F * lunge);
        P.rx(EAR_R, 0.45F * lunge);

        return Math.max(coil, lunge);
    }

    // ------------------------------------------------------------------------------------------------
    // DEATH, d = 0..1 over 20 ticks. The vanilla renderer tips the mob onto its side; this is the pose
    // on top of that: head jerks back then drops, jaw falls open, legs go rigid and twitch, tail goes limp.
    // ------------------------------------------------------------------------------------------------
    private static void buildDeath(Pose P, float d, float a) {
        P.clear();
        float k = sstep(0.0F, 0.2F, d);
        float twitch = (1.0F - sstep(0.5F, 1.0F, d)) * Mth.sin(a * 1.6F);
        float back = 1.0F - sstep(0.12F, 0.4F, d);
        float drop = sstep(0.12F, 0.5F, d);
        P.rx(NECK, (0.45F * back - 0.25F * drop) * k);
        P.rx(HEAD, (0.35F * back - 0.15F * drop) * k);
        P.rx(JAW, -0.45F * k);
        for (int b : new int[]{FL, FR}) {
            P.rx(b, 1.05F * k + twitch * 0.10F); P.rx(b + 1, 0.25F * k); P.rx(b + 2, 0.40F * k);
        }
        for (int b : new int[]{BL, BR}) {
            P.rx(b, -0.55F * k - twitch * 0.10F); P.rx(b + 1, -0.20F * k); P.rx(b + 2, 0.30F * k);
        }
        P.rx(TAIL, 0.55F * k);
        P.rz(EAR_L, 0.5F * sstep(0.2F, 0.6F, d));
        P.rz(EAR_R, -0.5F * sstep(0.2F, 0.6F, d));
        P.mv(CHASSIS, 0.0F, -0.8F * k, 0.0F);
    }
}
