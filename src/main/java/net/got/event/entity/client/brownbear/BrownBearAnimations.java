package net.got.event.entity.client.brownbear;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * Procedural pendulum-swing animation for the brown bear (replaces keyframe AnimationDefinitions).
 *
 * <h3>Axis conventions (standard Minecraft EntityModel frame, +Y down, -Z forward, +X left)</h3>
 * <ul>
 *   <li>{@code +xRot}: head/front/jaw tips DOWN; hanging leg swings BACKWARD ({@code +Z}).</li>
 *   <li>{@code -xRot}: head/front/jaw tips UP; hanging leg swings FORWARD ({@code -Z}).</li>
 *   <li>{@code +yRot}: turns toward the bear's RIGHT (matches vanilla {@code state.yRot}).</li>
 *   <li>{@code +zRot}: rolls left side DOWN; flicks upward left ear outward ({@code +X}).</li>
 *   <li>{@code -y}: UP. {@code -z}: FORWARD.</li>
 * </ul>
 * All pose values are additive on top of the rest pose defined in {@link BrownBearModel#createBodyLayer()}.
 */
public final class BrownBearAnimations {

    // ---- part slots (order must match BrownBearModel.parts) ----
    static final int CHASSIS = 0, NECK = 1, HEAD = 2, JAW = 3, EAR_L = 4, EAR_R = 5, TAIL = 6;
    /** Each leg = 2 slots: +0 hip/shoulder, +1 lower + paw. */
    static final int FL = 7, FR = 9, BL = 11, BR = 13;
    static final int PART_COUNT = 15;

    private static final float PI = (float) Math.PI;

    // Chassis pivot sits at (0, 12, 0); rear hips sit at (0, 12.5, 13.5).
    // Pitching chassis around the rear hips keeps the hind paws planted when rearing/standing!
    private static final float CHASSIS_Y = 12.0F, CHASSIS_Z = 0.0F;
    private static final float HIND_HIP_Y = 12.5F, HIND_HIP_Z = 13.5F;

    private static final float STAND_PITCH = -1.02F; // ~58 deg up
    private static final float DEATH_TICKS = 20.0F;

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
        void mix(Pose o, float t) { for (int i = 0; i < v.length; i++) v[i] += (o.v[i] - v[i]) * t; }

        /** Pitch the whole chassis around point (qy, qz) in root space instead of its own pivot. */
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

    private static float pow8(float x) {
        float x2 = x * x, x4 = x2 * x2;
        return x4 * x4;
    }

    public void apply(BrownBearModel model, BrownBearRenderState s) {
        for (ModelPart part : model.parts) {
            part.resetPose();
        }

        float amt = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);

        // 1) locomotion (idle fades out as the bear begins moving)
        buildIdle(idle, s.ageInTicks);
        buildWalk(walk, s.gaitPhase, amt);
        buildRun(run, s.gaitPhase, amt);
        walk.mix(run, s.runBlend);

        pose.copyFrom(idle);
        pose.scale(1.0F - 0.72F * amt);
        pose.add(walk, 1.0F);

        // 2) swipe / bite attack layered on top
        float attackEnv = 0.0F;
        if (s.attackProgress >= 0.0F) {
            attackEnv = buildAttack(layer, s.attackProgress);
            pose.scale(1.0F - 0.75F * attackEnv);
            pose.add(layer, 1.0F);
        }

        // 3) standing roar (when hurt/enraged) and death replace pose by weight
        if (s.standAmount > 0.001F) {
            buildStand(layer, s.standTime);
            pose.mix(layer, s.standAmount);
        }

        float deathK = 0.0F;
        if (s.deathTime > 0.0F) {
            float d = Mth.clamp(s.deathTime / DEATH_TICKS, 0.0F, 1.0F);
            buildDeath(layer, d, s.ageInTicks);
            deathK = sstep(0.0F, 0.12F, d);
            pose.mix(layer, deathK);
        }

        // 4) vanilla-style head tracking split across neck and head
        float track = (1.0F - 0.75F * s.standAmount) * (1.0F - deathK);
        float yaw = Mth.clamp(s.yRot, -35.0F, 35.0F) * Mth.DEG_TO_RAD * track;
        float pitch = Mth.clamp(s.xRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * track;
        pose.ry(NECK, yaw * 0.35F);
        pose.ry(HEAD, yaw * 0.65F);
        pose.rx(NECK, pitch * 0.35F);
        pose.rx(HEAD, pitch * 0.65F);

        // 5) write additive offsets back to model parts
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
    // IDLE: heavy chest breathing, slow look-around, jaw pant, ear flicks, tail twitch
    // ------------------------------------------------------------------------------------------------
    private static void buildIdle(Pose P, float a) {
        P.clear();
        P.mv(CHASSIS, 0.0F, -Mth.sin(a * 0.07F) * 0.22F, 0.0F);
        P.rx(NECK, -Mth.sin(a * 0.07F + 0.5F) * 0.03F);
        P.ry(HEAD, Mth.sin(a * 0.027F) * 0.20F);
        P.rx(HEAD, Mth.sin(a * 0.043F + 1.0F) * 0.04F);
        P.rx(JAW, 0.03F + 0.035F * Mth.sin(a * 0.08F));

        float fl = Mth.sin(a * 0.095F);
        float fr = Mth.sin(a * 0.095F + 2.3F);
        P.rz(EAR_L, 0.30F * pow8(Math.max(0.0F, fl)));
        P.rz(EAR_R, -0.30F * pow8(Math.max(0.0F, fr)));

        P.ry(TAIL, Mth.sin(a * 0.06F) * 0.20F);
        P.rx(TAIL, Mth.sin(a * 0.045F) * 0.04F);
    }

    // ------------------------------------------------------------------------------------------------
    // Pendulum two-segment leg helper.
    // -xRot swings the leg FORWARD (-Z); +xRot swings it BACKWARD (+Z).
    // ------------------------------------------------------------------------------------------------
    private static void leg(Pose P, int base, float f, float ph,
                            float shA, float lgA, float kneeTuck, float lag, float amt) {
        float t = f + ph;
        float sh = -Mth.cos(t) * shA * amt;
        float swing = Math.max(0.0F, -Mth.sin(t));
        float lg = (-Mth.cos(t - lag) * lgA + swing * kneeTuck) * amt;
        P.rx(base, sh);
        P.rx(base + 1, lg);
    }

    // ------------------------------------------------------------------------------------------------
    // WALK: lumbering bear roll — slight amble offset, heavy shoulder sway, steady head
    // ------------------------------------------------------------------------------------------------
    private static void buildWalk(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F,       0.38F, 0.16F, 0.22F, 0.85F, amt);
        leg(P, BR, f, 0.24F,      0.40F, 0.16F, 0.22F, 0.90F, amt);
        leg(P, FR, f, PI,         0.38F, 0.16F, 0.22F, 0.85F, amt);
        leg(P, BL, f, PI + 0.24F, 0.40F, 0.16F, 0.22F, 0.90F, amt);

        P.mv(CHASSIS, 0.0F, (0.12F + Mth.cos(2.0F * f) * 0.34F) * amt, 0.0F);
        P.rz(CHASSIS, Mth.sin(f) * 0.045F * amt);
        P.rx(CHASSIS, Mth.sin(2.0F * f) * 0.02F * amt);

        P.rx(NECK, Mth.cos(2.0F * f) * 0.03F * amt);
        P.rx(HEAD, -Mth.cos(2.0F * f) * 0.03F * amt);
        P.rz(HEAD, -Mth.sin(f) * 0.03F * amt);
        P.ry(TAIL, Mth.sin(f) * 0.22F * amt);
        P.rz(EAR_L, Mth.sin(2.0F * f) * 0.05F * amt);
        P.rz(EAR_R, -Mth.sin(2.0F * f) * 0.05F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // RUN: heavy charging gallop — forelegs reach together, hind legs drive together, jaws agape
    // ------------------------------------------------------------------------------------------------
    private static void buildRun(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F,             0.62F, 0.24F, 0.36F, 0.90F, amt);
        leg(P, FR, f, 0.35F,            0.62F, 0.24F, 0.36F, 0.90F, amt);
        leg(P, BL, f, PI * 0.85F,       0.68F, 0.26F, 0.36F, 0.95F, amt);
        leg(P, BR, f, PI * 0.85F + 0.35F, 0.68F, 0.26F, 0.36F, 0.95F, amt);

        float bound = Mth.sin(f + 0.85F);
        P.mv(CHASSIS, 0.0F, (0.45F - bound * 0.90F) * amt, 0.0F);
        P.rx(CHASSIS, -bound * 0.07F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.025F * amt);

        P.rx(NECK, 0.06F * amt + bound * 0.07F * amt);
        P.rx(HEAD, -0.05F * amt - bound * 0.04F * amt);
        P.rx(JAW, (0.14F + 0.05F * bound) * amt);
        P.rx(EAR_L, -0.35F * amt);
        P.rx(EAR_R, -0.35F * amt);
        P.rx(TAIL, 0.35F * amt);
        P.ry(TAIL, Mth.sin(f * 2.0F) * 0.12F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // STAND: bear rears tall onto its hind legs (pivoted around the hind hips), paws raised, jaw roaring
    // ------------------------------------------------------------------------------------------------
    private static void buildStand(Pose P, float t) {
        P.clear();
        P.pitchAbout(STAND_PITCH, HIND_HIP_Y, HIND_HIP_Z);
        // Keep hind legs planted upright on the ground while the body rears up
        for (int b : new int[]{BL, BR}) {
            P.rx(b, -STAND_PITCH * 0.85F);
            P.rx(b + 1, -STAND_PITCH * 0.15F);
        }
        // Forelegs held out in front of chest, paws hanging ready to swipe
        float wave = Mth.sin(t * 0.28F) * 0.14F;
        P.rx(FL, 0.35F + wave);
        P.rx(FL + 1, 0.35F);
        P.rz(FL, 0.15F);

        P.rx(FR, 0.35F - wave);
        P.rx(FR + 1, 0.35F);
        P.rz(FR, -0.15F);

        // Counter-pitch neck & head forward so the bear looks at its threat and roars
        P.rx(NECK, 0.45F);
        P.rx(HEAD, 0.35F + Mth.sin(t * 0.32F) * 0.04F);
        P.ry(HEAD, Mth.sin(t * 0.18F) * 0.08F);
        P.rx(JAW, 0.36F + 0.10F * Mth.sin(t * 0.45F));
        P.rx(EAR_L, -0.25F);
        P.rx(EAR_R, -0.25F);
        P.rx(TAIL, 0.45F);
    }

    // ------------------------------------------------------------------------------------------------
    // ATTACK (u = 0..1 over 24 ticks): rear up slightly -> double-paw slam & bite -> recover
    // ------------------------------------------------------------------------------------------------
    private static float buildAttack(Pose P, float u) {
        P.clear();
        float rear  = sstep(0.0F, 0.28F, u) * (1.0F - sstep(0.32F, 0.56F, u));
        float slam  = sstep(0.28F, 0.52F, u) * (1.0F - sstep(0.68F, 1.0F, u));
        float bite  = sstep(0.22F, 0.42F, u) * (1.0F - sstep(0.55F, 0.65F, u));

        // Rear back around hind hips, then slam forward
        P.pitchAbout(-0.42F * rear + 0.12F * slam, HIND_HIP_Y, HIND_HIP_Z);
        for (int b : new int[]{BL, BR}) {
            P.rx(b, 0.42F * rear - 0.12F * slam);
        }
        // Front paws wind up high then swipe/slam downward
        P.rx(FL, -0.65F * rear + 0.25F * slam);
        P.rx(FL + 1, 0.30F * rear + 0.15F * slam);
        P.rz(FL, 0.18F * rear - 0.08F * slam);

        P.rx(FR, -0.55F * rear + 0.30F * slam);
        P.rx(FR + 1, 0.30F * rear + 0.15F * slam);
        P.rz(FR, -0.18F * rear + 0.08F * slam);

        P.rx(NECK, 0.20F * rear + 0.12F * slam);
        P.rx(HEAD, 0.15F * rear + 0.18F * slam);
        P.rx(JAW, 0.55F * bite);
        P.rx(EAR_L, -0.35F * Math.max(rear, slam));
        P.rx(EAR_R, -0.35F * Math.max(rear, slam));

        return Math.max(rear, slam);
    }

    // ------------------------------------------------------------------------------------------------
    // DEATH (d = 0..1 over 20 ticks): head/jaw drop, legs stiffen with fading twitch, ears droop
    // ------------------------------------------------------------------------------------------------
    private static void buildDeath(Pose P, float d, float a) {
        P.clear();
        float k = sstep(0.0F, 0.2F, d);
        float twitch = (1.0F - sstep(0.5F, 1.0F, d)) * Mth.sin(a * 1.5F);
        float back = 1.0F - sstep(0.12F, 0.4F, d);
        float drop = sstep(0.12F, 0.5F, d);

        P.rx(NECK, (-0.30F * back + 0.25F * drop) * k);
        P.rx(HEAD, (-0.25F * back + 0.15F * drop) * k);
        P.rx(JAW, 0.42F * k);
        for (int b : new int[]{FL, FR}) {
            P.rx(b, -0.85F * k - twitch * 0.08F);
            P.rx(b + 1, -0.20F * k);
        }
        for (int b : new int[]{BL, BR}) {
            P.rx(b, 0.55F * k + twitch * 0.08F);
            P.rx(b + 1, -0.20F * k);
        }
        P.rx(TAIL, -0.35F * k);
        P.rz(EAR_L, 0.45F * sstep(0.2F, 0.6F, d));
        P.rz(EAR_R, -0.45F * sstep(0.2F, 0.6F, d));
        P.mv(CHASSIS, 0.0F, 0.9F * k, 0.0F);
    }
}
