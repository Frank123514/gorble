package net.got.event.entity.client.stag;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * Procedural pendulum-swing animation for the stag (replaces keyframe AnimationDefinitions).
 *
 * <h3>Why procedural?</h3>
 * Walk and run are classic vanilla-style pendulum swings driven by a gait phase accumulated
 * from actual horizontal distance travelled so hooves plant cleanly without skating.
 *
 * <h3>Axis conventions (standard Minecraft EntityModel frame, +Y down, -Z forward, +X left)</h3>
 * <ul>
 *   <li>{@code +xRot}: head/front tips DOWN; hanging leg swings BACKWARD ({@code +Z}).</li>
 *   <li>{@code -xRot}: head/front tips UP; hanging leg swings FORWARD ({@code -Z}).</li>
 *   <li>{@code +yRot}: turns toward the stag's RIGHT (matches vanilla {@code state.yRot}).</li>
 *   <li>{@code +zRot}: rolls left side DOWN; tips upward left ear outward ({@code +X}).</li>
 *   <li>{@code -y}: UP. {@code -z}: FORWARD.</li>
 * </ul>
 * All pose values are additive on top of the rest pose defined in {@link StagModel#createBodyLayer()}.
 */
public final class StagAnimations {

    // ---- part slots (order must match StagModel.parts) ----
    static final int CHASSIS = 0, NECK = 1, HEAD = 2, EAR_L = 3, EAR_R = 4, TAIL = 5;
    /** Each leg = 2 slots: +0 hip/shoulder, +1 lower (knee/hock). */
    static final int FL = 6, FR = 8, BL = 10, BR = 12;
    static final int PART_COUNT = 14;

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

    public void apply(StagModel model, StagRenderState s) {
        for (ModelPart part : model.parts) {
            part.resetPose();
        }

        float amt = Mth.clamp(s.walkAnimationSpeed, 0.0F, 1.0F);

        // 1) locomotion (idle fades smoothly as the stag starts moving)
        buildIdle(idle, s.ageInTicks);
        buildWalk(walk, s.gaitPhase, amt);
        buildRun(run, s.gaitPhase, amt);
        walk.mix(run, s.runBlend);

        pose.copyFrom(idle);
        pose.scale(1.0F - 0.75F * amt);
        pose.add(walk, 1.0F);

        // 2) death pose
        float deathK = 0.0F;
        if (s.deathTime > 0.0F) {
            float d = Mth.clamp(s.deathTime / DEATH_TICKS, 0.0F, 1.0F);
            buildDeath(layer, d, s.ageInTicks);
            deathK = sstep(0.0F, 0.12F, d);
            pose.mix(layer, deathK);
        }

        // 3) vanilla-style head tracking split across neck and skull
        float track = 1.0F - deathK;
        float yaw = Mth.clamp(s.yRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * track;
        float pitch = Mth.clamp(s.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * track;
        pose.ry(NECK, yaw * 0.35F);
        pose.ry(HEAD, yaw * 0.65F);
        pose.rx(NECK, pitch * 0.35F);
        pose.rx(HEAD, pitch * 0.65F);

        // 4) write additive offsets back to model parts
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
    // IDLE: gentle breathing, alert look-around, crisp ear flicks, tail twitch
    // ------------------------------------------------------------------------------------------------
    private static void buildIdle(Pose P, float a) {
        P.clear();
        P.mv(CHASSIS, 0.0F, -Mth.sin(a * 0.08F) * 0.16F, 0.0F);
        P.rx(NECK, -Mth.sin(a * 0.08F + 0.5F) * 0.022F);
        P.ry(HEAD, Mth.sin(a * 0.029F) * 0.22F);
        P.rx(HEAD, Mth.sin(a * 0.045F + 1.0F) * 0.04F);

        float fl = Mth.sin(a * 0.10F);
        float fr = Mth.sin(a * 0.10F + 2.4F);
        P.rz(EAR_L, 0.30F * pow8(Math.max(0.0F, fl)));
        P.rz(EAR_R, -0.30F * pow8(Math.max(0.0F, fr)));

        P.ry(TAIL, Mth.sin(a * 0.07F) * 0.20F);
        P.rz(TAIL, Mth.sin(a * 0.11F) * 0.12F);
        P.rx(TAIL, Mth.sin(a * 0.05F) * 0.04F);
    }

    // ------------------------------------------------------------------------------------------------
    // Pendulum two-segment leg helper.
    // -xRot swings the leg FORWARD (-Z); +xRot swings it BACKWARD (+Z).
    // Upper segment swings as a clean cosine pendulum; lower segment trails with phase lag plus a
    // swing-phase knee tuck so hooves clear the ground and snap straight before footfall.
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
    // WALK: crisp diagonal trot (FL+BR opposite FR+BL), steady head poise, double-bounce body
    // ------------------------------------------------------------------------------------------------
    private static void buildWalk(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F, 0.42F, 0.15F, 0.24F, 0.85F, amt);
        leg(P, BR, f, 0.0F, 0.44F, 0.16F, 0.22F, 0.90F, amt);
        leg(P, FR, f, PI,   0.42F, 0.15F, 0.24F, 0.85F, amt);
        leg(P, BL, f, PI,   0.44F, 0.16F, 0.22F, 0.90F, amt);

        P.mv(CHASSIS, 0.0F, (0.08F + Mth.cos(2.0F * f) * 0.28F) * amt, 0.0F);
        P.rx(CHASSIS, Mth.sin(f) * 0.02F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.025F * amt);

        P.rx(NECK, Mth.cos(2.0F * f) * 0.035F * amt);
        P.rx(HEAD, -Mth.cos(2.0F * f) * 0.035F * amt);

        P.rx(TAIL, 0.10F * amt);
        P.ry(TAIL, Mth.sin(f) * 0.22F * amt);
        P.rz(EAR_L, Mth.sin(2.0F * f) * 0.05F * amt);
        P.rz(EAR_R, -Mth.sin(2.0F * f) * 0.05F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // RUN: bounding gallop. Forelegs reach together, hind legs drive together half a cycle later,
    // body arcs and pitches, neck leans forward, tail lifts, ears angle back.
    // ------------------------------------------------------------------------------------------------
    private static void buildRun(Pose P, float f, float amt) {
        P.clear();
        leg(P, FL, f, 0.0F,            0.66F, 0.22F, 0.38F, 0.85F, amt);
        leg(P, FR, f, 0.32F,           0.66F, 0.22F, 0.38F, 0.85F, amt);
        leg(P, BL, f, PI * 0.85F,      0.72F, 0.24F, 0.34F, 0.95F, amt);
        leg(P, BR, f, PI * 0.85F + 0.32F, 0.72F, 0.24F, 0.34F, 0.95F, amt);

        float bound = Mth.sin(f + 0.9F);
        P.mv(CHASSIS, 0.0F, (0.35F - bound * 0.95F) * amt, 0.0F);
        P.rx(CHASSIS, -bound * 0.075F * amt);
        P.rz(CHASSIS, Mth.sin(f) * 0.02F * amt);

        P.rx(NECK, 0.12F * amt + bound * 0.07F * amt);
        P.rx(HEAD, -0.08F * amt - bound * 0.04F * amt);

        P.rx(TAIL, 0.45F * amt);
        P.ry(TAIL, Mth.sin(f * 2.0F) * 0.12F * amt);
        P.rx(EAR_L, -0.25F * amt);
        P.rx(EAR_R, -0.25F * amt);
    }

    // ------------------------------------------------------------------------------------------------
    // DEATH: d = 0..1 over 20 ticks. Head jerks back then drops, legs stiffen and twitch, ears droop.
    // ------------------------------------------------------------------------------------------------
    private static void buildDeath(Pose P, float d, float a) {
        P.clear();
        float k = sstep(0.0F, 0.2F, d);
        float twitch = (1.0F - sstep(0.5F, 1.0F, d)) * Mth.sin(a * 1.6F);
        float back = 1.0F - sstep(0.12F, 0.4F, d);
        float drop = sstep(0.12F, 0.5F, d);
        P.rx(NECK, (-0.35F * back + 0.25F * drop) * k);
        P.rx(HEAD, (-0.25F * back + 0.15F * drop) * k);
        for (int b : new int[]{FL, FR}) {
            P.rx(b, -0.85F * k - twitch * 0.08F);
            P.rx(b + 1, 0.20F * k);
        }
        for (int b : new int[]{BL, BR}) {
            P.rx(b, 0.55F * k + twitch * 0.08F);
            P.rx(b + 1, 0.20F * k);
        }
        P.rx(TAIL, -0.35F * k);
        P.rz(EAR_L, 0.45F * sstep(0.2F, 0.6F, d));
        P.rz(EAR_R, -0.45F * sstep(0.2F, 0.6F, d));
        P.mv(CHASSIS, 0.0F, 0.8F * k, 0.0F);
    }
}
