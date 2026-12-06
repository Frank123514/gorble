package net.got.event.entity.client.mammoth;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * Procedural pendulum-swing animation for the mammoth (replaces keyframe AnimationDefinitions).
 *
 * <h3>Why procedural?</h3>
 * Walk and charge are heavy pendulum swings driven by a gait phase accumulated from actual
 * horizontal distance travelled, so the mammoth's pillar legs plant solidly without skating.
 *
 * <h3>Axis conventions (standard Minecraft EntityModel frame, +Y down, -Z forward, +X left)</h3>
 * <ul>
 *   <li>{@code +xRot}: head/front tips DOWN; hanging leg or trunk swings BACKWARD ({@code +Z}).</li>
 *   <li>{@code -xRot}: head/front tips UP; hanging leg or trunk swings FORWARD ({@code -Z}).</li>
 *   <li>{@code +yRot}: turns toward the mammoth's RIGHT (matches vanilla {@code state.yRot}).</li>
 *   <li>{@code +zRot}: rolls left side DOWN; swings hanging trunk toward RIGHT ({@code -X}).</li>
 *   <li>{@code -y}: UP. {@code -z}: FORWARD.</li>
 * </ul>
 * All pose values are additive on top of the rest pose defined in {@link MammothModel#createBodyLayer()}.
 */
public final class MammothAnimations {

    // ---- part slots (order must match MammothModel.parts) ----
    static final int CHASSIS = 0, SHOULDER = 1, HEAD = 2, EAR_L = 3, EAR_R = 4, TAIL = 5;
    static final int TRUNK_A = 6, TRUNK_B = 7, TRUNK_C = 8, TRUNK_D = 9;
    /** Each leg = 2 slots: +0 hip/shoulder, +1 foot pad. */
    static final int FL = 10, FR = 12, BL = 14, BR = 16;
    static final int PART_COUNT = 18;

    private static final float PI = (float) Math.PI;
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

    public void apply(MammothModel model, MammothRenderState s) {
        for (ModelPart part : model.parts) {
            part.resetPose();
        }

        float amt = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);

        // 1) locomotion (idle fades smoothly as the mammoth begins moving)
        buildIdle(idle, s.ageInTicks);
        buildWalk(walk, s.gaitPhase, amt);
        buildRun(run, s.gaitPhase, amt);
        walk.mix(run, s.runBlend);

        pose.copyFrom(idle);
        pose.scale(1.0F - 0.70F * amt);
        pose.add(walk, 1.0F);

        // 2) tusk gore / trunk slam attack layered on top
        float attackEnv = 0.0F;
        if (s.attackProgress >= 0.0F) {
            attackEnv = buildAttack(layer, s.attackProgress);
            pose.scale(1.0F - 0.50F * attackEnv);
            pose.add(layer, 1.0F);
        }

        // 3) death pose
        float deathK = 0.0F;
        if (s.deathTime > 0.0F) {
            float d = Mth.clamp(s.deathTime / DEATH_TICKS, 0.0F, 1.0F);
            buildDeath(layer, d, s.ageInTicks);
            deathK = sstep(0.0F, 0.12F, d);
            pose.mix(layer, deathK);
        }

        // 4) vanilla-style head tracking (suppressed during attack swing and death)
        float track = (1.0F - 0.65F * attackEnv) * (1.0F - deathK);
        float yaw = Mth.clamp(s.yRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * track;
        float pitch = Mth.clamp(s.xRot, -20.0F, 20.0F) * Mth.DEG_TO_RAD * track;
        pose.ry(HEAD, yaw);
        pose.rx(HEAD, pitch);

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
    // IDLE: deep slow breathing, travelling S-wave trunk sway, ear flaps, lazy tail swish
    // ------------------------------------------------------------------------------------------------
    private static void buildIdle(Pose P, float a) {
        P.clear();
        P.mv(CHASSIS, 0.0F, -Mth.sin(a * 0.055F) * 0.18F, 0.0F);
        P.rx(SHOULDER, -Mth.sin(a * 0.055F + 0.4F) * 0.025F);
        P.rx(HEAD, Mth.sin(a * 0.045F + 0.8F) * 0.035F);
        P.ry(HEAD, Mth.sin(a * 0.024F) * 0.12F);

        // Travelling trunk S-wave (gentle forward/back curl + side-to-side sway)
        float t = a * 0.055F;
        P.rx(TRUNK_A, -Mth.sin(t)        * 0.07F);
        P.rx(TRUNK_B, -Mth.sin(t - 0.5F) * 0.10F);
        P.rx(TRUNK_C, -Mth.sin(t - 1.0F) * 0.13F);
        P.rx(TRUNK_D, -Mth.sin(t - 1.5F) * 0.16F);

        float ts = a * 0.042F;
        P.rz(TRUNK_A, Mth.sin(ts)        * 0.05F);
        P.rz(TRUNK_B, Mth.sin(ts - 0.4F) * 0.07F);
        P.rz(TRUNK_C, Mth.sin(ts - 0.8F) * 0.09F);
        P.rz(TRUNK_D, Mth.sin(ts - 1.2F) * 0.11F);

        // Periodic ear flaps (positive yRot on EAR_L, negative yRot on EAR_R flare outward/forward)
        float flap = 0.04F * Mth.sin(a * 0.06F) + 0.24F * pow8(Math.max(0.0F, Mth.sin(a * 0.075F)));
        P.ry(EAR_L, flap);
        P.ry(EAR_R, -flap);

        P.rz(TAIL, Mth.sin(a * 0.065F) * 0.14F);
        P.rx(TAIL, Mth.sin(a * 0.04F) * 0.04F);
    }

    // ------------------------------------------------------------------------------------------------
    // Pendulum pillar-leg helper:
    // Upper column swings as a smooth cosine pendulum (-xRot forward, +xRot backward).
    // Foot pad counter-flexes to stay mostly flat against the ground during stance and tips back
    // slightly during the forward swing.
    // ------------------------------------------------------------------------------------------------
    private static void leg(Pose P, int base, float f, float ph, float shA, float footFollow, float amt) {
        float t = f + ph;
        float sh = -Mth.cos(t) * shA * amt;
        float swing = Math.max(0.0F, -Mth.sin(t));
        float foot = -sh * footFollow + swing * 0.12F * amt;
        P.rx(base, sh);
        P.rx(base + 1, foot);
    }

    // ------------------------------------------------------------------------------------------------
    // WALK: heavy lumbering diagonal-amble stride, body roll, trunk pendulum, ear bounce
    // ------------------------------------------------------------------------------------------------
    private static void buildWalk(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F,      0.40F, 0.55F, amt);
        leg(P, BR, f, 0.22F,     0.40F, 0.55F, amt);
        leg(P, FR, f, PI,        0.40F, 0.55F, amt);
        leg(P, BL, f, PI + 0.22F,0.40F, 0.55F, amt);

        P.mv(CHASSIS, 0.0F, (0.10F + Mth.cos(2.0F * f) * 0.34F) * amt, 0.0F);
        P.rz(CHASSIS, Mth.sin(f) * 0.035F * amt);
        P.rx(CHASSIS, Mth.sin(2.0F * f) * 0.018F * amt);
        P.rx(SHOULDER, Mth.cos(2.0F * f) * 0.035F * amt);

        P.rx(HEAD, -Mth.cos(2.0F * f) * 0.025F * amt);
        P.rz(HEAD, -Mth.sin(f) * 0.025F * amt);

        // Trunk sways lazily with the stride
        P.rx(TRUNK_A, (0.04F - Mth.cos(2.0F * f) * 0.06F) * amt);
        P.rx(TRUNK_B, (0.05F - Mth.cos(2.0F * f - 0.5F) * 0.08F) * amt);
        P.rx(TRUNK_C, (0.06F - Mth.cos(2.0F * f - 1.0F) * 0.10F) * amt);
        P.rx(TRUNK_D, (0.06F - Mth.cos(2.0F * f - 1.4F) * 0.12F) * amt);
        P.rz(TRUNK_A, Mth.sin(f) * 0.06F * amt);
        P.rz(TRUNK_B, Mth.sin(f - 0.4F) * 0.08F * amt);
        P.rz(TRUNK_C, Mth.sin(f - 0.8F) * 0.10F * amt);
        P.rz(TRUNK_D, Mth.sin(f - 1.2F) * 0.12F * amt);

        float earBob = (0.10F + Mth.sin(2.0F * f) * 0.08F) * amt;
        P.ry(EAR_L, earBob);
        P.ry(EAR_R, -earBob);

        P.rx(TAIL, 0.10F * amt);
        P.rz(TAIL, Mth.sin(f) * 0.24F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // RUN: heavy charging stride — head lowered, tusks aimed, trunk curled up, ears flared
    // ------------------------------------------------------------------------------------------------
    private static void buildRun(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F,             0.60F, 0.45F, amt);
        leg(P, FR, f, 0.45F,            0.60F, 0.45F, amt);
        leg(P, BL, f, PI * 0.85F,       0.62F, 0.45F, amt);
        leg(P, BR, f, PI * 0.85F + 0.45F, 0.62F, 0.45F, amt);

        float bound = Mth.sin(f + 0.85F);
        P.mv(CHASSIS, 0.0F, (0.35F - bound * 0.75F) * amt, 0.0F);
        P.rx(CHASSIS, -bound * 0.055F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.03F * amt);
        P.rx(SHOULDER, bound * 0.045F * amt);

        // Head lowers slightly to present tusks while trunk curls forward/up
        P.rx(HEAD, 0.12F * amt + bound * 0.03F * amt);
        P.rx(TRUNK_A, (-0.18F - Mth.sin(f) * 0.12F) * amt);
        P.rx(TRUNK_B, (-0.22F - Mth.sin(f - 0.4F) * 0.15F) * amt);
        P.rx(TRUNK_C, (-0.26F - Mth.sin(f - 0.8F) * 0.18F) * amt);
        P.rx(TRUNK_D, (-0.30F - Mth.sin(f - 1.2F) * 0.20F) * amt);

        // Ears flared wide during charge
        P.ry(EAR_L, (0.28F + Mth.sin(2.0F * f) * 0.08F) * amt);
        P.ry(EAR_R, -(0.28F + Mth.sin(2.0F * f) * 0.08F) * amt);

        P.rx(TAIL, 0.30F * amt);
        P.rz(TAIL, Mth.sin(f * 2.0F) * 0.18F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // ATTACK (u = 0..1 over 20 ticks): wind up -> heavy tusk gore & trunk slam -> recover
    // ------------------------------------------------------------------------------------------------
    private static float buildAttack(Pose P, float u) {
        P.clear();
        float windup = sstep(0.0F, 0.25F, u) * (1.0F - sstep(0.28F, 0.48F, u));
        float slam   = sstep(0.25F, 0.48F, u) * (1.0F - sstep(0.65F, 1.0F, u));
        float gore   = sstep(0.42F, 0.56F, u) * (1.0F - sstep(0.68F, 0.92F, u));

        // Wind up: rock back onto hind legs, lift front, raise head & curl trunk high
        P.rx(CHASSIS, -0.14F * windup + 0.10F * slam - 0.08F * gore);
        P.mv(CHASSIS, 0.0F, -1.2F * windup + 0.8F * slam, -2.2F * slam);
        P.rx(FL, -0.40F * windup + 0.18F * slam);
        P.rx(FR, -0.35F * windup + 0.18F * slam);

        // Head dips into target then hooks UP with the tusks
        P.rx(HEAD, -0.22F * windup + 0.28F * slam - 0.45F * gore);
        P.rx(TRUNK_A, -0.40F * windup + 0.35F * slam - 0.20F * gore);
        P.rx(TRUNK_B, -0.45F * windup + 0.40F * slam - 0.25F * gore);
        P.rx(TRUNK_C, -0.50F * windup + 0.45F * slam - 0.30F * gore);
        P.rx(TRUNK_D, -0.55F * windup + 0.50F * slam - 0.35F * gore);

        float flare = Math.max(windup, slam);
        P.ry(EAR_L, 0.35F * flare);
        P.ry(EAR_R, -0.35F * flare);
        P.rx(SHOULDER, -0.10F * windup + 0.12F * slam);

        return Math.max(windup, slam);
    }

    // ------------------------------------------------------------------------------------------------
    // DEATH (d = 0..1 over 20 ticks): vanilla tips the mob onto its side; this adds head/trunk slack
    // and leg stiffening with a fading twitch.
    // ------------------------------------------------------------------------------------------------
    private static void buildDeath(Pose P, float d, float a) {
        P.clear();
        float k = sstep(0.0F, 0.25F, d);
        float twitch = (1.0F - sstep(0.5F, 1.0F, d)) * Mth.sin(a * 1.4F);

        P.mv(CHASSIS, 0.0F, 1.4F * k, 0.0F);
        P.rx(HEAD, 0.30F * k);
        P.rx(TRUNK_A, 0.25F * k);
        P.rx(TRUNK_B, 0.25F * k);
        P.rx(TRUNK_C, 0.25F * k);
        P.rx(TRUNK_D, 0.25F * k);

        for (int b : new int[]{FL, FR}) {
            P.rx(b, -0.75F * k - twitch * 0.06F);
            P.rx(b + 1, 0.15F * k);
        }
        for (int b : new int[]{BL, BR}) {
            P.rx(b, 0.50F * k + twitch * 0.06F);
            P.rx(b + 1, 0.15F * k);
        }
        P.rx(TAIL, -0.30F * k);
        P.ry(EAR_L, -0.25F * k);
        P.ry(EAR_R, 0.25F * k);
    }
}
