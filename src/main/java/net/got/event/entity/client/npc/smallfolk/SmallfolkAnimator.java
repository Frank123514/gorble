package net.got.event.entity.client.npc.smallfolk;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.got.event.entity.npc.NpcWeaponStyle;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;

/**
 * Procedural animation engine shared by Smallfolk NPCs and players.
 * <p>
 * Built in the crisp modern Minecraft "pendulum swing" style with C2-continuous
 * {@code smootherstep} envelopes and living follow-through arcs so every swing,
 * thrust, stride, climb, and gesture glides smoothly without snapping or freezing:
 * <ul>
 *   <li>Waist/hip-pivoted torso math matching {@link ModelPart#translateAndRotate} ({@code Rz * Ry * Rx})
 *       so head, body, arms, and every worn armor layer stay locked together with zero floating seams.</li>
 *   <li>Base locomotion: breathing idle, crisp pendulum walk, athletic pumping run, jump/apex/fall,
 *       hand-over-hand ladder climb, horse saddle (idle/trot/gallop) &amp; generic passenger seating.</li>
 *   <li>Layered weapon attacks:
 *       <ul>
 *         <li>Fists (2-move): right cross, left jab.</li>
 *         <li>Sword (4-move): right slash, left slash, stab, overhead swing.</li>
 *         <li>Axe/hammer (3-move): right slash, left slash, overhead swing (no stab).</li>
 *         <li>Spear (1-move): stab only (basic weapon thrust).</li>
 *         <li>Bow: sideways archer stance, smooth draw w/ tension tremor, loose &amp; recoil.</li>
 *       </ul>
 *   </li>
 *   <li>Client-driven conversational talking animation for NPCs with natural phrase cadence, pauses,
 *       4 distinct per-NPC styles, expressive head tilts/nods, and weapon-safe arm damping.</li>
 * </ul>
 */
public final class SmallfolkAnimator {

    private static final float HIP_Y_DEFAULT = 12.0F;
    private static final float SHOULDER_X = 5.0F;
    private static final float SHOULDER_Y = 2.0F;

    private SmallfolkAnimator() {}

    public static boolean applyIfAnimated(HumanoidModel<?> model, HumanoidRenderState state) {
        return applyIfAnimated(model, state, false);
    }

    /**
     * Returns {@code true} when {@code state} belongs to an animated player who is also
     * using a non-bow/non-spear item whose vanilla arm pose (eating, shield blocking,
     * spyglass, crossbow, toot horn, brush, trident throw) should be preserved.
     */
    public static boolean needsVanillaItemArmPose(HumanoidRenderState state) {
        if (state instanceof SmallfolkRenderState) return false;
        HumanoidAnimState anim = state.getRenderData(HumanoidAnimState.KEY);
        if (anim == null) return false;
        if (state instanceof AvatarRenderState avatar && avatar.isSpectator) return false;
        if (state.hasPose(Pose.SLEEPING) || state.isFallFlying || state.isVisuallySwimming || state.isAutoSpinAttack) {
            return false;
        }
        return shouldPreserveVanillaArmPose(state, HumanoidArm.RIGHT, state.rightArmPose)
                || shouldPreserveVanillaArmPose(state, HumanoidArm.LEFT, state.leftArmPose);
    }

    public static boolean applyIfAnimated(HumanoidModel<?> model, HumanoidRenderState state, boolean vanillaAlreadyApplied) {
        if (state instanceof SmallfolkRenderState sf) {
            model.allParts().forEach(ModelPart::resetPose);
            apply(model, sf);
            return true;
        }

        HumanoidAnimState anim = state.getRenderData(HumanoidAnimState.KEY);
        if (anim == null) return false;
        if (state instanceof AvatarRenderState avatar && avatar.isSpectator) return false;
        if (state.hasPose(Pose.SLEEPING) || state.isFallFlying || state.isVisuallySwimming || state.isAutoSpinAttack) {
            return false;
        }

        boolean keepRight = vanillaAlreadyApplied && shouldPreserveVanillaArmPose(state, HumanoidArm.RIGHT, state.rightArmPose);
        boolean keepLeft  = vanillaAlreadyApplied && shouldPreserveVanillaArmPose(state, HumanoidArm.LEFT,  state.leftArmPose);

        float rX = 0, rY = 0, rZ = 0, lX = 0, lY = 0, lZ = 0;
        if (keepRight) {
            rX = model.rightArm.xRot;
            rY = model.rightArm.yRot;
            rZ = model.rightArm.zRot;
        }
        if (keepLeft) {
            lX = model.leftArm.xRot;
            lY = model.leftArm.yRot;
            lZ = model.leftArm.zRot;
        }

        model.allParts().forEach(ModelPart::resetPose);
        apply(model, state, anim);

        if (keepRight) {
            model.rightArm.xRot = rX;
            model.rightArm.yRot = rY;
            model.rightArm.zRot = rZ;
        }
        if (keepLeft) {
            model.leftArm.xRot = lX;
            model.leftArm.yRot = lY;
            model.leftArm.zRot = lZ;
        }
        net.got.client.animation.FirstPersonBodyState.adjust(model, state);
        return true;
    }

    private static boolean shouldPreserveVanillaArmPose(HumanoidRenderState state, HumanoidArm arm,
                                                        HumanoidModel.ArmPose pose) {
        if (pose == HumanoidModel.ArmPose.BLOCK
                || pose == HumanoidModel.ArmPose.CROSSBOW_CHARGE
                || pose == HumanoidModel.ArmPose.CROSSBOW_HOLD
                || pose == HumanoidModel.ArmPose.SPYGLASS
                || pose == HumanoidModel.ArmPose.TOOT_HORN
                || pose == HumanoidModel.ArmPose.BRUSH
                || pose == HumanoidModel.ArmPose.THROW_TRIDENT) {
            return true;
        }
        if (state.isUsingItem) {
            InteractionHand armHand = (arm == state.mainArm) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (state.useItemHand == armHand) {
                ItemStack stack = state.getUseItemStackForArm(arm);
                NpcWeaponStyle style = NpcWeaponStyle.classify(stack);
                return style != NpcWeaponStyle.BOW && style != NpcWeaponStyle.SPEAR
                        && style != NpcWeaponStyle.PIKE;
            }
        }
        return false;
    }

    public static void apply(HumanoidModel<?> model, SmallfolkRenderState s) {
        apply(model, s, HumanoidAnimState.fromSmallfolk(s));
    }

    public static void apply(HumanoidModel<?> model, HumanoidRenderState s, HumanoidAnimState a) {
        if (s.hasPose(Pose.SLEEPING) || s.isFallFlying || s.isVisuallySwimming) {
            applyFallbackPose(model, s);
            return;
        }

        final ModelPart head     = model.head;
        final ModelPart body     = model.body;
        final ModelPart rightArm = model.rightArm;
        final ModelPart leftArm  = model.leftArm;
        final ModelPart rightLeg = model.rightLeg;
        final ModelPart leftLeg  = model.leftLeg;

        final float age  = s.ageInTicks + a.entitySeed * 37.0F;
        final float spd  = smoother(a.groundSpeed);
        final float run  = smoother(a.runBlend);
        final float jump = smoother(a.jumpBlend);
        final float clmb = smoother(a.climbBlend);
        final float ride = smoother(a.rideBlend);
        final float talk = smoother(a.talkBlend);

        final NpcWeaponStyle weapon = a.weaponStyle != null ? a.weaponStyle : NpcWeaponStyle.FIST;

        PoseRig rig = new PoseRig();

        // 1. Ground locomotion (idle <-> pendulum walk <-> athletic run)
        applyGround(rig, age, a.groundGaitPhase, spd, run, weapon, a.hasOffhandShield);

        // 2. Airborne jump / apex / fall blended over ground
        if (jump > 0.001F && ride < 0.99F && clmb < 0.99F) {
            PoseRig air = new PoseRig();
            applyJump(air, age, a.verticalVelocity, a.groundGaitPhase, spd);
            rig.lerp(air, jump * (1.0F - ride) * (1.0F - clmb));
        }

        // 3. Ladder climbing blended over ground/air
        if (clmb > 0.001F && ride < 0.99F) {
            PoseRig climb = new PoseRig();
            applyClimb(climb, a.climbPhase, a.climbDirection, age);
            rig.lerp(climb, clmb * (1.0F - ride));
        }

        // 4. Horse riding or generic passenger seating
        if (ride > 0.001F) {
            PoseRig seated = new PoseRig();
            if (a.isRidingHorse) {
                applyHorseRide(seated, age, a.mountSpeed, weapon, a.hasOffhandShield);
            } else {
                applyGenericSeat(seated, age, weapon, a.hasOffhandShield);
            }
            rig.lerp(seated, ride);
        }

        // 5. Conversational talking (NPCs only; damped while climbing/attacking)
        final boolean isBowUsing = weapon == NpcWeaponStyle.BOW && a.bowDrawProgress > 0.001F;
        final float attackActive = (a.customAttackProgress >= 0.0F || isBowUsing) ? 1.0F : 0.0F;
        if (talk > 0.001F && clmb < 0.5F && attackActive < 0.99F) {
            applyTalking(rig, a, weapon, talk * (1.0F - clmb * 0.8F) * (1.0F - attackActive));
        }

        final boolean twoHanded = isTwoHanded(a, weapon);

        // 6. Combat attacks & wood chopping (silky C2-continuous arcs)
        float headLock = 0.0F;
        if (a.chopBlend > 0.001F && weapon == NpcWeaponStyle.AXE) {
            headLock = Math.max(headLock, applyWoodChop(rig, a.chopPhase, smoother(a.chopBlend), a.hasOffhandShield, ride));
        } else if (weapon == NpcWeaponStyle.BOW && (a.bowDrawProgress > 0.001F || a.customAttackProgress >= 0.0F || a.bowReleaseRecoil > 0.001F)) {
            headLock = Math.max(headLock, applyBowAttack(rig, s, a, ride, age));
        } else if (a.customAttackProgress >= 0.0F && a.customAttackProgress <= 1.0F) {
            headLock = Math.max(headLock, applyMeleeAttack(rig, a, weapon, ride));
        }

        // 7. Sneaking tuck (players already get a -2px render offset from AvatarRenderer)
        if (s.isCrouching) {
            rig.bodyX += 0.42F;
            rig.hipY  += a.isPlayer ? 0.4F : 2.4F;
            rig.hipZ  += 2.5F;
            rig.armRX += 0.30F;
            rig.armLX += 0.30F;
        }

        // 8. Hurt recoil punch
        if (s.hasRedOverlay && a.customAttackProgress < 0.0F) {
            float hurtJolt = Mth.sin(s.ageInTicks * 1.15F) * 0.055F;
            rig.bodyX -= 0.075F;
            rig.headX -= 0.095F;
            rig.bodyZ += hurtJolt;
        }

        // Mirror pose cleanly for left-handed players before adding camera-space head tracking.
        if (s.mainArm == HumanoidArm.LEFT) {
            rig.mirror();
        }

        // 9. Head look tracking (counter-stabilized cleanly against body twist)
        float lookWeight = 1.0F - 0.58F * headLock - 0.32F * clmb;
        float targetYaw   = Mth.clamp(s.yRot, -65.0F, 65.0F) * Mth.DEG_TO_RAD;
        float targetPitch = Mth.clamp(s.xRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
        if (talk > 0.001F) {
            targetYaw   = Mth.clamp(targetYaw, -0.85F, 0.85F);
            targetPitch = Mth.clamp(targetPitch, -0.55F, 0.55F);
        }
        rig.headY += targetYaw * lookWeight;
        rig.headX += targetPitch * lookWeight;

        // 10. Commit rig to ModelParts using exact hip-pivot attachment math!
        commitToModel(rig, head, body, rightArm, leftArm, rightLeg, leftLeg);

        // 11. Two-handed stances and grip
        if (twoHanded && clmb < 0.99F) {
            poseTwoHanded(model, s, a, weapon, 1.0F - clmb);
        }
    }

    // ── Base Locomotion ───────────────────────────────────────────────────────

    private static void applyGround(PoseRig r, float age, float phase, float spd, float run,
                                    NpcWeaponStyle weapon, boolean hasShield) {
        final float c  = Mth.cos(phase);
        final float s  = Mth.sin(phase);
        final float c2 = Mth.cos(phase * 2.0F);
        final float idle = 1.0F - spd;

        final float breathe  = Mth.sin(age * 0.072F);
        final float slowSway = Mth.sin(age * 0.030F);

        final float legAmp     = Mth.lerp(run, 0.70F, 1.15F);
        final float armAmp     = Mth.lerp(run, 0.56F, 1.08F);
        final float armBias    = Mth.lerp(run, -0.05F, -0.22F);
        final float armOutBase = Mth.lerp(run, 0.068F, 0.14F);
        final float bodyLean   = Mth.lerp(run, 0.07F, 0.26F);
        final float bodyTwist  = Mth.lerp(run, 0.11F, 0.20F);
        final float bodyRoll   = Mth.lerp(run, 0.030F, 0.064F);
        final float dipAmp     = Mth.lerp(run, 0.78F, 1.38F);
        final float dipOffset  = Mth.lerp(run, 0.0F, -0.32F);

        // Smooth inverted-pendulum legs
        r.legRX = -c * legAmp * spd;
        r.legLX =  c * legAmp * spd;
        r.legRY =  0.025F * idle + 0.02F * spd;
        r.legLY = -0.025F * idle - 0.02F * spd;
        r.legRZ =  0.015F * idle;
        r.legLZ = -0.015F * idle;

        // Opposition arms with smooth outward hip clearance
        float rSwing =  c * armAmp * spd + armBias * spd;
        float lSwing = -c * armAmp * spd + armBias * spd;
        r.armRX = rSwing + breathe * 0.018F * idle;
        r.armLX = lSwing - breathe * 0.018F * idle;
        r.armRY = -Mth.clamp(-rSwing, 0.0F, 1.0F) * (0.14F * run + 0.04F) * spd;
        r.armLY =  Mth.clamp(-lSwing, 0.0F, 1.0F) * (0.14F * run + 0.04F) * spd;
        r.armRZ =  (0.052F + breathe * 0.016F) * idle + (armOutBase + Math.max(0.0F, -rSwing) * 0.07F) * spd;
        r.armLZ = -(0.052F + breathe * 0.016F) * idle - (armOutBase + Math.max(0.0F, -lSwing) * 0.07F) * spd;

        // Smooth double-bounce dip (using (1 - c2) * 0.5 instead of sharp |c| corner!)
        float softBounce = 0.5F - 0.5F * c2;
        r.bodyX = bodyLean * spd + (0.5F + 0.5F * c2) * Mth.lerp(run, 0.022F, 0.048F) * spd + breathe * 0.022F * idle;
        r.bodyY = c * bodyTwist * spd + slowSway * 0.025F * idle;
        r.bodyZ = s * bodyRoll * spd + slowSway * 0.018F * idle;
        r.hipY  = HIP_Y_DEFAULT + (softBounce * dipAmp + dipOffset) * spd + breathe * 0.22F * idle;

        // Counter-stabilized head with gentle footfall nod
        r.headX = -r.bodyX * 0.72F + c2 * Mth.lerp(run, 0.034F, 0.058F) * spd - breathe * 0.015F * idle;
        r.headY = -r.bodyY * 0.78F;
        r.headZ = -r.bodyZ * 0.65F;

        applyWeaponCarry(r, weapon, spd, run, c, age);

        if (hasShield) {
            float guardMix = Mth.lerp(run, 0.72F, 0.85F);
            float shBob = s * 0.048F * spd;
            r.armLX = Mth.lerp(guardMix, r.armLX, -0.34F - 0.16F * run + shBob);
            r.armLY = Mth.lerp(guardMix, r.armLY,  0.34F + 0.18F * run);
            r.armLZ = Mth.lerp(guardMix, r.armLZ, -0.10F - 0.04F * run);
        }
    }

    private static void applyWeaponCarry(PoseRig r, NpcWeaponStyle weapon, float spd, float run, float strideCos, float age) {
        if (weapon == NpcWeaponStyle.FIST) return;
        float sway = Mth.sin(age * 0.072F + 0.6F) * 0.024F;
        switch (weapon) {
            case SWORD -> {
                float targetX = Mth.lerp(run, -0.28F + strideCos * 0.20F * spd,  0.20F + strideCos * 0.44F);
                float targetY = Mth.lerp(run, -0.08F, -0.15F);
                float targetZ = Mth.lerp(run,  0.12F + sway,  0.22F);
                float w = Mth.lerp(spd, 0.62F, 0.72F);
                r.armRX = Mth.lerp(w, r.armRX, targetX);
                r.armRY = Mth.lerp(w, r.armRY, targetY);
                r.armRZ = Mth.lerp(w, r.armRZ, targetZ);
            }
            case SPEAR, PIKE -> {
                // Clean upright-forward sentinel carry (no vanilla lance tilt).
                float targetX = Mth.lerp(run, -0.40F + strideCos * 0.16F * spd, -0.78F + strideCos * 0.20F);
                float targetY = Mth.lerp(run, -0.06F, -0.10F);
                float targetZ = Mth.lerp(run,  0.11F + sway * 0.7F,  0.16F);
                float w = Mth.lerp(spd, 0.74F, 0.80F);
                r.armRX = Mth.lerp(w, r.armRX, targetX);
                r.armRY = Mth.lerp(w, r.armRY, targetY);
                r.armRZ = Mth.lerp(w, r.armRZ, targetZ);
            }
            case AXE -> {
                float targetX = Mth.lerp(run, -0.16F + strideCos * 0.26F * spd,  0.14F + strideCos * 0.50F);
                float targetY = -0.05F;
                float targetZ = Mth.lerp(run,  0.16F + sway,  0.24F);
                float w = Mth.lerp(spd, 0.60F, 0.70F);
                r.armRX = Mth.lerp(w, r.armRX, targetX);
                r.armRY = Mth.lerp(w, r.armRY, targetY);
                r.armRZ = Mth.lerp(w, r.armRZ, targetZ);
            }
            case BOW -> {
                float targetX = -0.26F + strideCos * 0.18F * spd;
                float targetZ =  0.14F + sway;
                r.armRX = Mth.lerp(0.65F, r.armRX, targetX);
                r.armRZ = Mth.lerp(0.65F, r.armRZ, targetZ);
            }
            default -> {}
        }
    }

    // ── Jumping (Launch -> Apex -> Fall) ──────────────────────────────────────

    private static void applyJump(PoseRig r, float age, float vy, float phase, float spd) {
        float up = Mth.clamp(vy / 0.38F, -1.0F, 1.0F);
        float rise = smoother(up);
        float fall = smoother(-up);
        float flutter = Mth.sin(age * 0.48F) * 0.075F * fall;

        float leadSign = (Mth.cos(phase) >= 0.0F) ? 1.0F : -1.0F;
        if (spd < 0.05F) leadSign = 1.0F;

        float riseLegR = -0.56F * leadSign;
        float riseLegL =  0.46F * leadSign;
        float fallLegR =  0.24F + flutter * 1.3F;
        float fallLegL = -0.30F - flutter * 1.3F;

        r.legRX = Mth.lerp(fall, Mth.lerp(rise, -0.26F, riseLegR), fallLegR);
        r.legLX = Mth.lerp(fall, Mth.lerp(rise,  0.26F, riseLegL), fallLegL);
        r.legRY =  0.05F;
        r.legLY = -0.05F;
        r.legRZ =  0.08F * (0.4F + 0.6F * fall);
        r.legLZ = -0.08F * (0.4F + 0.6F * fall);

        r.armRX = Mth.lerp(fall, Mth.lerp(rise, -0.30F, -0.60F), -0.90F + flutter);
        r.armLX = Mth.lerp(fall, Mth.lerp(rise, -0.20F, -0.18F), -0.80F - flutter);
        r.armRZ =  0.34F + 0.22F * fall + flutter * 0.6F;
        r.armLZ = -0.34F - 0.22F * fall - flutter * 0.6F;

        r.bodyX = Mth.lerp(fall, 0.13F * rise + 0.05F, -0.05F);
        r.bodyY = leadSign * 0.09F * rise;
        r.bodyZ = Mth.sin(age * 0.30F) * 0.035F * fall;
        r.hipY  = HIP_Y_DEFAULT - 0.52F * rise - 0.32F * fall;

        r.headX = -r.bodyX * 0.7F - 0.12F * rise + 0.11F * fall;
        r.headY = -r.bodyY * 0.5F;
    }

    // ── Ladder Climbing (Hand-over-hand) ──────────────────────────────────────

    private static void applyClimb(PoseRig r, float climbPhase, float dir, float age) {
        final float s = Mth.sin(climbPhase);
        final float c = Mth.cos(climbPhase);
        final float softWave = 0.5F - 0.5F * Mth.cos(climbPhase * 2.0F);
        final float moving = Math.abs(dir) > 0.05F ? 1.0F : 0.15F;

        r.armRX = -2.22F + s * 0.55F;
        r.armLX = -2.22F - s * 0.55F;
        r.armRY =  0.08F * c;
        r.armLY = -0.08F * c;
        r.armRZ =  0.10F + softWave * 0.055F;
        r.armLZ = -0.10F - softWave * 0.055F;

        r.legRX = -0.58F - s * 0.45F;
        r.legLX = -0.58F + s * 0.45F;
        r.legRY =  0.10F;
        r.legLY = -0.10F;
        r.legRZ =  0.06F;
        r.legLZ = -0.06F;

        r.bodyX = 0.09F;
        r.bodyY = s * 0.125F;
        r.bodyZ = c * 0.072F * moving;
        r.hipY  = HIP_Y_DEFAULT + softWave * 0.58F * moving;
        r.hipZ  = 0.9F;

        float headPitch = dir > 0.05F ? -0.34F : (dir < -0.05F ? 0.22F : -0.10F + Mth.sin(age * 0.06F) * 0.05F);
        r.headX = headPitch - r.bodyX;
        r.headY = -r.bodyY * 0.6F;
        r.headZ = -r.bodyZ * 0.5F;
    }

    // ── Horse Riding (Idle Saddle / Trot / Gallop) ────────────────────────────

    private static void applyHorseRide(PoseRig r, float age, float mountSpd,
                                       NpcWeaponStyle weapon, boolean hasShield) {
        final float ms     = Mth.clamp(mountSpd, 0.0F, 1.0F);
        final float gallop = smoother((ms - 0.32F) / 0.52F);
        final float trot   = smoother(ms / 0.34F) * (1.0F - gallop);
        final float idle   = 1.0F - smoother(ms * 2.5F);

        final float breathe = Mth.sin(age * 0.075F);
        final float trotBob = Mth.sin(age * 0.52F);
        final float galSin  = Mth.sin(age * 0.68F);
        final float galCos  = Mth.cos(age * 0.68F);

        // Straddling legs straight down by both sides of the horse (like actually riding it)
        r.legRX = -0.22F + 0.06F * galSin * gallop;
        r.legLX = -0.22F + 0.06F * galSin * gallop;
        r.legRY =  0.08F;
        r.legLY = -0.08F;
        r.legRZ =  0.28F;
        r.legLZ = -0.28F;

        r.bodyX = 0.05F + breathe * 0.02F * idle + 0.05F * trot + (0.20F + galCos * 0.07F) * gallop;
        r.bodyY = Mth.sin(age * 0.26F) * 0.04F * trot;
        r.bodyZ = Mth.sin(age * 0.26F) * 0.032F * trot + Mth.sin(age * 0.34F) * 0.038F * gallop;
        r.hipY  = HIP_Y_DEFAULT + 0.45F + breathe * 0.16F * idle + trotBob * 0.62F * trot + galSin * 1.0F * gallop;

        float reinBounce = trotBob * 0.068F * trot + galCos * 0.105F * gallop;
        r.armRX = -0.68F + reinBounce - 0.10F * gallop;
        r.armLX = -0.68F + reinBounce - 0.10F * gallop;
        r.armRY = -0.18F;
        r.armLY =  0.18F;
        r.armRZ =  0.10F;
        r.armLZ = -0.10F;

        if (weapon == NpcWeaponStyle.SPEAR || weapon == NpcWeaponStyle.PIKE) {
            r.armRX = -0.95F + reinBounce * 0.6F - 0.15F * gallop;
            r.armRY = -0.06F;
            r.armRZ =  0.12F;
        } else if (weapon == NpcWeaponStyle.SWORD) {
            r.armRX = -0.46F + reinBounce * 0.7F;
            r.armRY = -0.10F;
            r.armRZ =  0.18F;
        } else if (weapon == NpcWeaponStyle.AXE) {
            r.armRX = -0.34F + reinBounce * 0.7F;
            r.armRY = -0.08F;
            r.armRZ =  0.22F;
        }

        if (hasShield) {
            r.armLX = -0.60F + reinBounce * 0.6F;
            r.armLY =  0.40F;
            r.armLZ = -0.12F;
        }

        r.headX = -r.bodyX * 0.85F + trotBob * 0.028F * trot + galSin * 0.032F * gallop;
        r.headY = -r.bodyY * 0.7F;
        r.headZ = -r.bodyZ * 0.6F;
    }

    private static void applyGenericSeat(PoseRig r, float age, NpcWeaponStyle weapon, boolean hasShield) {
        final float breathe = Mth.sin(age * 0.072F);
        r.legRX = -1.40F;
        r.legLX = -1.40F;
        r.legRY =  0.28F;
        r.legLY = -0.28F;
        r.legRZ =  0.08F;
        r.legLZ = -0.08F;

        r.bodyX = 0.04F + breathe * 0.02F;
        r.hipY  = HIP_Y_DEFAULT + 0.5F + breathe * 0.14F;

        r.armRX = weapon == NpcWeaponStyle.FIST ? -0.62F : -0.42F;
        r.armLX = hasShield ? -0.48F : -0.62F;
        r.armRY = -0.12F;
        r.armLY = hasShield ? 0.34F : 0.12F;
        r.armRZ =  0.08F;
        r.armLZ = -0.08F;
        r.headX = -r.bodyX * 0.5F;
    }

    // ── Redone Talking (Smooth Client-Driven Conversational Cadence) ──────────

    private static void applyTalking(PoseRig r, HumanoidAnimState a, NpcWeaponStyle weapon, float w) {
        final float t = a.talkTime + a.entitySeed * 91.0F;
        final float seed = a.entitySeed;

        float phraseRaw = Mth.sin(t * 0.058F + seed * 3.1F) * 0.65F
                        + Mth.sin(t * 0.025F + seed * 7.3F) * 0.45F
                        + 0.15F;
        float phrase = smoother((phraseRaw + 0.10F) / 0.78F);

        float beat  = Mth.sin(t * 0.22F + seed * 11.0F);
        float beat2 = Mth.sin(t * 0.145F + seed * 5.7F + 1.4F);
        float emph  = 0.5F - 0.5F * Mth.cos(t * 0.088F + seed * 2.3F);

        float rHandScale = (weapon == NpcWeaponStyle.FIST) ? 1.0F : 0.26F;
        float lHandScale = a.hasOffhandShield ? 0.22F : 1.0F;

        float headNod    = (0.042F + 0.090F * beat * phrase + 0.045F * emph * phrase) * w;
        float headTilt   = (Mth.sin(t * 0.070F + seed * 4.2F) * 0.105F * (0.45F + 0.55F * phrase)) * w;
        float headGlance = Mth.sin(t * 0.048F + seed * 6.5F) * 0.115F * (0.35F + 0.65F * (1.0F - phrase)) * w;
        r.headX += headNod;
        r.headZ += headTilt;
        r.headY += headGlance;

        float leanIn = (0.042F + 0.052F * phrase + 0.028F * emph * phrase) * w;
        r.bodyX += leanIn;

        switch (a.talkStyle & 3) {
            case 0 -> {
                float g = phrase * (0.55F + 0.45F * beat2) * w * rHandScale;
                r.armRX = Mth.lerp(g * 0.85F, r.armRX, -0.58F - 0.22F * emph);
                r.armRY = Mth.lerp(g * 0.70F, r.armRY, -0.22F + 0.20F * beat);
                r.armRZ = Mth.lerp(g * 0.70F, r.armRZ,  0.16F + 0.10F * emph);
                r.bodyY += -0.048F * phrase * beat2 * w;
                r.bodyZ +=  0.024F * headTilt;
            }
            case 1 -> {
                float alt = Mth.sin(t * 0.082F + seed * 8.1F);
                float gR = phrase * smoother((alt + 0.28F) / 0.90F) * w * rHandScale;
                float gL = phrase * smoother((-alt + 0.28F) / 0.90F) * w * lHandScale;
                r.armRX = Mth.lerp(gR * 0.90F, r.armRX, -0.82F + 0.22F * beat);
                r.armRY = Mth.lerp(gR * 0.75F, r.armRY, -0.18F + 0.25F * beat2);
                r.armRZ = Mth.lerp(gR * 0.75F, r.armRZ,  0.22F + 0.11F * (0.5F - 0.5F * Mth.cos(t * 0.22F)));

                r.armLX = Mth.lerp(gL * 0.90F, r.armLX, -0.78F - 0.20F * beat);
                r.armLY = Mth.lerp(gL * 0.75F, r.armLY,  0.18F - 0.23F * beat2);
                r.armLZ = Mth.lerp(gL * 0.75F, r.armLZ, -0.22F - 0.11F * (0.5F - 0.5F * Mth.cos(t * 0.22F)));

                r.bodyY += (gR - gL) * 0.090F;
                r.bodyZ += (gR - gL) * 0.030F;
            }
            case 2 -> {
                float open = (0.5F + 0.5F * Mth.sin(t * 0.11F + seed * 4.4F)) * phrase * w;
                float gR = open * rHandScale;
                float gL = open * lHandScale;
                r.armRX = Mth.lerp(gR * 0.92F, r.armRX, -0.98F + 0.25F * beat);
                r.armRY = Mth.lerp(gR * 0.80F, r.armRY, -0.34F + 0.27F * emph);
                r.armRZ = Mth.lerp(gR * 0.80F, r.armRZ,  0.34F + 0.17F * emph);

                r.armLX = Mth.lerp(gL * 0.92F, r.armLX, -0.94F - 0.22F * beat);
                r.armLY = Mth.lerp(gL * 0.80F, r.armLY,  0.32F - 0.25F * emph);
                r.armLZ = Mth.lerp(gL * 0.80F, r.armLZ, -0.32F - 0.15F * emph);

                r.bodyX += 0.042F * emph * phrase * w;
                r.bodyY += 0.075F * beat2 * phrase * w;
                r.hipY  += 0.26F * emph * phrase * w;
            }
            default -> {
                float pulse = smoother((Mth.sin(t * 0.068F + seed * 5.0F) - 0.25F) / 0.60F) * phrase * w;
                float useLeft = (weapon != NpcWeaponStyle.FIST && !a.hasOffhandShield) ? 1.0F : 0.0F;
                if (useLeft > 0.5F) {
                    float g = pulse * lHandScale;
                    r.armLX = Mth.lerp(g * 0.80F, r.armLX, -0.68F + 0.18F * beat);
                    r.armLY = Mth.lerp(g * 0.70F, r.armLY,  0.22F);
                    r.armLZ = Mth.lerp(g * 0.70F, r.armLZ, -0.18F);
                    r.bodyY += -0.048F * g;
                } else {
                    float g = pulse * rHandScale;
                    r.armRX = Mth.lerp(g * 0.80F, r.armRX, -0.62F + 0.16F * beat);
                    r.armRY = Mth.lerp(g * 0.70F, r.armRY, -0.18F);
                    r.armRZ = Mth.lerp(g * 0.70F, r.armRZ,  0.16F);
                    r.bodyY += 0.048F * g;
                }
            }
        }
    }

    // ── Melee Attacks (Silky C2-Continuous Curves + Follow-Through Drift) ─────

    private static float applyMeleeAttack(PoseRig r, HumanoidAnimState a, NpcWeaponStyle weapon, float ride) {
        final float p = Mth.clamp(a.customAttackProgress, 0.0F, 1.0F);
        final int variant = Math.floorMod(a.attackVariant, Math.max(1, weapon.comboCount));
        final float groundOnly = 1.0F - ride;

        return switch (weapon) {
            case PIKE  -> attackThrust(r, p, a.hasOffhandShield, groundOnly, 1.0F);
            case FIST  -> attackFist(r, p, variant, groundOnly);
            case SWORD -> attackSword(r, p, variant, a.hasOffhandShield, groundOnly);
            case SPEAR -> attackSpear(r, p, variant, a.hasOffhandShield, groundOnly);
            case AXE   -> attackAxe(r, p, variant, a.hasOffhandShield, groundOnly);
            default    -> 0.0F;
        };
    }

    /** Silky 1-2 brawler jab/cross combo with opposite guard hand. */
    private static float attackFist(PoseRig r, float p, int variant, float groundOnly) {
        float env    = smoother(p / 0.22F) * (1.0F - smoother((p - 0.66F) / 0.34F));
        float coil   = smoother(p / 0.28F);
        float strike = smoother((p - 0.20F) / 0.28F);
        float drift  = smoother((p - 0.48F) / 0.52F) * 0.08F; // living follow-through

        float ext = Mth.lerp(strike, -0.32F * coil, 1.0F + drift);
        float pos = Math.max(0.0F, ext);

        boolean rightPunch = (variant == 0);
        float punchX = Mth.lerp(pos, -0.76F, -1.60F) + Math.min(0.0F, ext) * -0.75F;
        float punchY = (rightPunch ? 0.16F : -0.16F) * pos;
        float punchZ =  rightPunch ? -0.05F : 0.05F;
        float punchFwd = -2.0F * pos;
        float twist = (rightPunch ? -1.0F : 1.0F) * (ext * 0.44F);

        float guardX = -1.14F;
        float guardY =  rightPunch ? 0.34F : -0.34F;
        float guardZ =  rightPunch ? 0.14F : -0.14F;

        if (rightPunch) {
            r.armRX = Mth.lerp(env, r.armRX, punchX);
            r.armRY = Mth.lerp(env, r.armRY, punchY);
            r.armRZ = Mth.lerp(env, r.armRZ, punchZ);
            r.armROffZ += punchFwd * env;
            r.armLX = Mth.lerp(env, r.armLX, guardX);
            r.armLY = Mth.lerp(env, r.armLY, guardY);
            r.armLZ = Mth.lerp(env, r.armLZ, guardZ);
        } else {
            r.armLX = Mth.lerp(env, r.armLX, punchX);
            r.armLY = Mth.lerp(env, r.armLY, punchY);
            r.armLZ = Mth.lerp(env, r.armLZ, punchZ);
            r.armLOffZ += punchFwd * env;
            r.armRX = Mth.lerp(env, r.armRX, guardX);
            r.armRY = Mth.lerp(env, r.armRY, guardY);
            r.armRZ = Mth.lerp(env, r.armRZ, guardZ);
        }

        r.bodyY = Mth.lerp(env, r.bodyY, twist);
        r.bodyX = Mth.lerp(env, r.bodyX, 0.16F * pos);
        if (groundOnly > 0.01F) {
            float l = env * pos * groundOnly;
            r.legRX += (rightPunch ? -0.24F : 0.26F) * l;
            r.legLX += (rightPunch ?  0.26F : -0.24F) * l;
            r.hipY  += 0.42F * l;
        }
        return env * 0.5F;
    }

    /**
     * Sword 4-move combo:
     * 0 = Right slash (high-right -> low-left),
     * 1 = Left slash (low-left -> high-right),
     * 2 = Stab (coiled straight lunge thrust),
     * 3 = Overhead swing (vertical chop straight down).
     */
    private static float attackSword(PoseRig r, float p, int variant, boolean hasShield, float groundOnly) {
        if (variant == 2) {
            return attackThrust(r, p, hasShield, groundOnly, 1.0F);
        }

        float env   = smoother(p / 0.20F) * (1.0F - smoother((p - 0.68F) / 0.32F));
        float wind  = smoother(p / 0.32F);
        float slash = smoother((p - 0.22F) / 0.32F);
        float drift = smoother((p - 0.52F) / 0.48F) * 0.06F; // subtle follow-through glide
        float sFlow = Mth.clamp(slash + drift, 0.0F, 1.06F);

        float armX, armY, armZ, bodyX, bodyY, bodyZ, armFwd, hipDrop, legLunge;
        if (variant == 0) {
            // 0: Right slash — arm raises flat (-Z) and sweeps WIDE right -> center -> left with the
            // blade leading comfortably along the swing arc (Rz * Ry * Rx).
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.48F, -0.48F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow, -0.04F,  0.16F));
            bodyZ = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow, -0.05F,  0.06F));
            armX  = Mth.lerp(wind, -0.28F, Mth.lerp(sFlow, -2.68F, -0.62F));
            armY  = -bodyY; // cancel commitToModel's +bodyY so the slash stays horizontally level!
            armZ  = Mth.lerp(wind,  0.12F, -1.50F);
            armFwd = -0.8F * slash;
            hipDrop = 0.45F * slash;
            legLunge = 0.24F * slash;
        } else if (variant == 1) {
            // 1: Left slash — arm raises flat (+Z) and sweeps EXTRA WIDE left -> center -> right
            // so the right arm clears the torso cleanly (Rz * Ry * Rx).
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow, -0.50F,  0.54F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow,  0.04F,  0.14F));
            bodyZ = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.05F, -0.06F));
            armX  = Mth.lerp(wind, -0.28F, Mth.lerp(sFlow, -2.76F, -0.48F));
            armY  = -bodyY; // cancel commitToModel's +bodyY so the slash stays horizontally level!
            armZ  = Mth.lerp(wind,  0.12F,  1.50F);
            armFwd = -0.8F * slash;
            hipDrop = 0.45F * slash;
            legLunge = 0.24F * slash;
        } else {
            // 3: Overhead swing (high vertical chop straight down)
            armX  = Mth.lerp(wind, -0.28F, Mth.lerp(sFlow, -2.82F, -0.45F));
            armY  = Mth.lerp(wind, -0.06F, Mth.lerp(sFlow,  0.10F, -0.06F));
            armZ  = Mth.lerp(wind,  0.12F, Mth.lerp(sFlow,  0.14F, -0.06F));
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.16F, -0.18F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow, -0.20F,  0.34F));
            bodyZ = 0.00F;
            armFwd = -0.80F * slash;
            hipDrop = 0.95F * slash;
            legLunge = 0.30F * slash;
        }

        r.armRX = Mth.lerp(env, r.armRX, armX);
        r.armRY = Mth.lerp(env, r.armRY, armY);
        r.armRZ = Mth.lerp(env, r.armRZ, armZ);
        r.armROffZ += armFwd * env;

        if (hasShield) {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(slash, -0.84F, -0.52F));
            r.armLY = Mth.lerp(env, r.armLY, Mth.lerp(slash,  0.46F,  0.22F));
            r.armLZ = Mth.lerp(env, r.armLZ, -0.18F);
        } else {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(slash, -0.36F, 0.28F));
            r.armLZ = Mth.lerp(env, r.armLZ, Mth.lerp(slash, -0.20F, -0.34F));
        }

        r.bodyX = Mth.lerp(env, r.bodyX, bodyX);
        r.bodyY = Mth.lerp(env, r.bodyY, bodyY);
        r.bodyZ = Mth.lerp(env, r.bodyZ, bodyZ);

        if (groundOnly > 0.01F) {
            float g = env * groundOnly;
            r.legRX +=  legLunge * g;
            r.legLX += -legLunge * g;
            r.hipY  +=  hipDrop * g;
        }
        return env * 0.62F;
    }

    /** Spear 3-move combo: 0 = right slash, 1 = left slash, 2 = stab. */
    private static float attackSpear(PoseRig r, float p, int variant, boolean hasShield, float groundOnly) {
        if (variant == 2) {
            return attackThrust(r, p, hasShield, groundOnly, 1.0F);
        }
        return attackSword(r, p, variant, hasShield, groundOnly);
    }

    /** Shared smooth coiled-lunge stab used by Spear (#2) and Sword (#2) with NO shoulder-socket clicking. */
    private static float attackThrust(PoseRig r, float p, boolean hasShield, float groundOnly, float reachScale) {
        float env    = smoother(p / 0.22F) * (1.0F - smoother((p - 0.68F) / 0.32F));
        float coil   = smoother(p / 0.34F);
        float thrust = smoother((p - 0.24F) / 0.30F);
        float drift  = smoother((p - 0.54F) / 0.46F) * 0.04F;
        float tFlow  = Mth.clamp(thrust + drift, 0.0F, 1.04F);

        float armX    = Mth.lerp(tFlow, -0.78F, -1.55F);
        float armY    = Mth.lerp(tFlow,  0.08F,  0.24F); // counters bodyY=-0.30 so tip drives dead-center!
        float armZ    = Mth.lerp(tFlow,  0.14F,  0.02F);
        // Very gentle shoulder reach (no big +2.2/-2.6 snap/click).
        float armOffZ = Mth.lerp(tFlow,  0.6F * reachScale, -0.9F * reachScale) * coil;

        float bodyY = Mth.lerp(tFlow,  0.30F, -0.30F) * coil;
        float bodyX = Mth.lerp(tFlow, -0.04F,  0.22F) * coil;

        r.armRX = Mth.lerp(env, r.armRX, armX);
        r.armRY = Mth.lerp(env, r.armRY, armY);
        r.armRZ = Mth.lerp(env, r.armRZ, armZ);
        r.armROffZ += armOffZ * env;

        if (hasShield) {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(thrust, -0.82F, -0.94F));
            r.armLY = Mth.lerp(env, r.armLY,  0.40F);
            r.armLZ = Mth.lerp(env, r.armLZ, -0.10F);
        } else {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(thrust, -0.58F, 0.20F));
            r.armLZ = Mth.lerp(env, r.armLZ, -0.22F);
        }

        r.bodyX = Mth.lerp(env, r.bodyX, bodyX);
        r.bodyY = Mth.lerp(env, r.bodyY, bodyY);

        if (groundOnly > 0.01F) {
            float l = env * thrust * groundOnly;
            r.legRX +=  0.28F * l;
            r.legLX += -0.30F * l;
            r.hipY  +=  0.50F * l;
        }
        return env * 0.56F;
    }

    /** Rhythmic continuous axe wood-chopping loop matching the wide horizontal left slash. */
    private static float applyWoodChop(PoseRig r, float phase, float blend, boolean hasShield, float groundOnly) {
        // One smooth repeating chop cycle (0..1)
        float cyc = (phase / (Mth.PI * 2.0F)) % 1.0F;
        if (cyc < 0.0F) cyc += 1.0F;

        float env   = smoother(cyc / 0.16F) * (1.0F - smoother((cyc - 0.78F) / 0.22F));
        float wind  = smoother(cyc / 0.34F);
        float slam  = easeInOutCubic((cyc - 0.28F) / 0.32F);
        float drift = smoother((cyc - 0.58F) / 0.42F) * 0.05F;
        float sFlow = Mth.clamp(slam + drift, 0.0F, 1.05F);
        float w = blend * env;

        float bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow, -0.56F,  0.58F));
        float bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow,  0.06F,  0.18F));
        float bodyZ = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.05F, -0.07F));
        float armX  = Mth.lerp(wind, -0.20F, Mth.lerp(sFlow, -2.80F, -0.44F));
        float armY  = -bodyY; // keep the horizontal chop dead level
        float armZ  = Mth.lerp(wind,  0.16F,  1.50F);

        r.armRX = Mth.lerp(w, r.armRX, armX);
        r.armRY = Mth.lerp(w, r.armRY, armY);
        r.armRZ = Mth.lerp(w, r.armRZ, armZ);
        r.bodyX = Mth.lerp(w, r.bodyX, bodyX);
        r.bodyY = Mth.lerp(w, r.bodyY, bodyY);
        r.bodyZ = Mth.lerp(w, r.bodyZ, bodyZ);

        if (hasShield) {
            r.armLX = Mth.lerp(w, r.armLX, Mth.lerp(slam, -0.78F, -0.46F));
            r.armLY = Mth.lerp(w, r.armLY,  0.38F);
            r.armLZ = Mth.lerp(w, r.armLZ, -0.18F);
        } else {
            r.armLX = Mth.lerp(w, r.armLX, Mth.lerp(slam, -0.90F, 0.34F));
            r.armLZ = Mth.lerp(w, r.armLZ, Mth.lerp(slam, -0.30F, -0.32F));
        }

        if (groundOnly > 0.01F) {
            float g = w * groundOnly;
            r.hipY  +=  0.60F * slam * g;
            r.legRX +=  0.22F * slam * g;
            r.legLX += -0.22F * slam * g;
        }
        return w * 0.45F;
    }

    /**
     * Axe / Hammer 3-move combo (NO stab):
     * 0 = Right slash (heavy right -> left cleave),
     * 1 = Left slash (heavy left -> right backhand cleave),
     * 2 = Overhead swing (brutal vertical overhead chop with smooth impact drop & soft shudder).
     */
    private static float attackAxe(PoseRig r, float p, int variant, boolean hasShield, float groundOnly) {
        float env   = smoother(p / 0.20F) * (1.0F - smoother((p - 0.72F) / 0.28F));
        float wind  = smoother(p / 0.38F);
        float slam  = easeInOutCubic((p - 0.30F) / 0.28F);
        float drift = smoother((p - 0.58F) / 0.42F) * 0.05F;
        float sFlow = Mth.clamp(slam + drift, 0.0F, 1.05F);

        float shudder = 0.0F;
        if (p > 0.56F && p < 0.80F) {
            float d = (p - 0.56F) * 14.0F;
            shudder = Mth.sin(d * 2.4F) * (float) Math.exp(-d * 0.60F);
        }

        float armX, armY, armZ, bodyX, bodyY, bodyZ, hipDrop, legLunge;
        if (variant == 0) {
            // 0: Heavy right slash — arm raises flat (-Z) and sweeps WIDE right -> center -> left.
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.54F, -0.52F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow, -0.06F,  0.20F));
            bodyZ = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow, -0.05F,  0.07F));
            armX  = Mth.lerp(wind, -0.20F, Mth.lerp(sFlow, -2.72F, -0.58F));
            armY  = -bodyY; // keep slash horizontally level with torso twist
            armZ  = Mth.lerp(wind,  0.16F, -1.50F);
            hipDrop = 0.65F * slam + shudder * 0.35F;
            legLunge = 0.26F * slam;
        } else if (variant == 1) {
            // 1: Heavy left slash — arm raises flat (+Z) and sweeps EXTRA WIDE left -> center -> right.
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow, -0.56F,  0.58F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow,  0.06F,  0.18F));
            bodyZ = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.05F, -0.07F));
            armX  = Mth.lerp(wind, -0.20F, Mth.lerp(sFlow, -2.80F, -0.44F));
            armY  = -bodyY; // keep slash horizontally level with torso twist
            armZ  = Mth.lerp(wind,  0.16F,  1.50F);
            hipDrop = 0.65F * slam + shudder * 0.35F;
            legLunge = 0.24F * slam;
        } else {
            // 2: Brutal overhead swing
            armX  = Mth.lerp(wind, -0.20F, Mth.lerp(sFlow, -2.90F, -0.38F));
            armY  = Mth.lerp(wind, -0.05F, Mth.lerp(sFlow,  0.14F, -0.10F));
            armZ  = Mth.lerp(wind,  0.16F, Mth.lerp(sFlow,  0.18F, -0.08F));
            bodyY = Mth.lerp(wind,  0.00F, Mth.lerp(sFlow,  0.22F, -0.24F));
            bodyX = Mth.lerp(wind,  0.04F, Mth.lerp(sFlow, -0.22F,  0.40F));
            bodyZ = 0.00F;
            hipDrop = 1.25F * slam + shudder * 0.62F;
            legLunge = 0.32F * slam;
        }

        r.armRX = Mth.lerp(env, r.armRX, armX);
        r.armRY = Mth.lerp(env, r.armRY, armY);
        r.armRZ = Mth.lerp(env, r.armRZ, armZ);
        r.bodyX = Mth.lerp(env, r.bodyX, bodyX);
        r.bodyY = Mth.lerp(env, r.bodyY, bodyY);
        r.bodyZ = Mth.lerp(env, r.bodyZ, bodyZ);

        if (hasShield) {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(slam, -0.78F, -0.46F));
            r.armLY = Mth.lerp(env, r.armLY,  0.38F);
            r.armLZ = Mth.lerp(env, r.armLZ, -0.18F);
        } else {
            r.armLX = Mth.lerp(env, r.armLX, Mth.lerp(slam, -0.90F, 0.34F));
            r.armLZ = Mth.lerp(env, r.armLZ, Mth.lerp(slam, -0.30F, -0.32F));
        }

        if (groundOnly > 0.01F) {
            float g = env * groundOnly;
            r.hipY  +=  hipDrop * g;
            r.legRX +=  legLunge * g;
            r.legLX += -legLunge * g;
        }
        return env * 0.68F;
    }

    // ── Dynamic Held-Weapon PoseStack Transforms (Slashes / Stabs / Overheads) ─

    /**
     * Rotates and shifts the held main-hand weapon inside {@code ItemInHandLayer.submitArmWithItem}
     * so the blade/spear moves crisply in sync with every attack (instead of staying glued rigidly
     * to the palm). Called for both Smallfolk NPCs and players.
     */
    public static void applyWeaponTransform(ArmedEntityRenderState renderState, HumanoidArm arm, PoseStack poseStack) {
        if (arm != renderState.mainArm) return;

        HumanoidAnimState a;
        if (renderState instanceof SmallfolkRenderState sf) {
            a = HumanoidAnimState.fromSmallfolk(sf);
        } else {
            a = renderState.getRenderData(HumanoidAnimState.KEY);
            if (a == null) return;
        }

        final NpcWeaponStyle weapon = a.weaponStyle != null ? a.weaponStyle : NpcWeaponStyle.FIST;
        if (weapon == NpcWeaponStyle.FIST || weapon == NpcWeaponStyle.BOW) return;

        final float side = (arm == HumanoidArm.LEFT) ? -1.0F : 1.0F;
        final float p = a.customAttackProgress;

        // seat the haft in the fist and stand the butt on the ground (offsets in model pixels)
        if (isPolearm(a)) {
            float rest = (1.0F - engagement(a)) * (1.0F - smoother(a.climbBlend));
            poseStack.translate(0.0F, -2.28F / 16.0F * rest, -0.16F / 16.0F * rest);
        }

        // Smooth baseline carry angle for spear (no jump/click when entering or leaving an attack!).
        float baseSpearPitch = 0.0F;
        if (weapon == NpcWeaponStyle.SPEAR || weapon == NpcWeaponStyle.PIKE) {
            float run = smoother(a.runBlend);
            float climb = smoother(a.climbBlend);
            baseSpearPitch = weapon == NpcWeaponStyle.PIKE
                    ? 0.0F
                    : (-10.0F - 20.0F * run) * (1.0F - climb);
        }

        // Wood chopping uses the left slash arm roll directly — no extra PoseStack tilt!
        if (weapon == NpcWeaponStyle.AXE && a.chopBlend > 0.001F) {
            if (isPolearm(a)) {
                poseStack.mulPose(Axis.XP.rotationDegrees(restPitch(a) * (1.0F - engagement(a))));
            }
            return;
        }

        if (p < 0.0F || p > 1.0F) {
            if (isPolearm(a)) {
                poseStack.mulPose(Axis.XP.rotationDegrees(restPitch(a)));
            } else if (Math.abs(baseSpearPitch) > 0.25F) {
                poseStack.mulPose(Axis.XP.rotationDegrees(baseSpearPitch));
            }
            return;
        }

        final int variant = Math.floorMod(a.attackVariant, Math.max(1, weapon.comboCount));

        // No PoseStack offsets or rolls for slashes! The arm itself rolls (±1.45 rad) so the
        // weapon rotates naturally WITH the closed hand and can NEVER float or detach.
        float pitchX = 0.0F;
        float rollZ  = 0.0F;

        switch (weapon) {
            case SWORD -> {
                if (variant == 2) {
                    // Sword stab: smooth forward leveling right in the hand.
                    float env = smoother(p / 0.22F) * (1.0F - smoother((p - 0.68F) / 0.32F));
                    pitchX = -45.0F * env;
                } else if (variant == 3) {
                    // Overhead swing: keep working cleanly just as before.
                    float env   = smoother(p / 0.20F) * (1.0F - smoother((p - 0.68F) / 0.32F));
                    float wind  = smoother(p / 0.32F);
                    float slash = smoother((p - 0.22F) / 0.32F);
                    float drift = smoother((p - 0.52F) / 0.48F) * 0.06F;
                    float sFlow = Mth.clamp(slash + drift, 0.0F, 1.06F);
                    pitchX = Mth.lerp(wind, 0.0F, Mth.lerp(sFlow, 28.0F, -54.0F)) * env;
                    rollZ  = Mth.lerp(wind, 0.0F, Mth.lerp(sFlow, -6.0F,   6.0F)) * env;
                }
            }
            case AXE -> {
                if (variant == 2) {
                    // Brutal overhead chop (same feel as before).
                    float env   = smoother(p / 0.20F) * (1.0F - smoother((p - 0.72F) / 0.28F));
                    float wind  = smoother(p / 0.38F);
                    float slam  = easeInOutCubic((p - 0.30F) / 0.28F);
                    float drift = smoother((p - 0.58F) / 0.42F) * 0.05F;
                    float sFlow = Mth.clamp(slam + drift, 0.0F, 1.05F);
                    float shudder = 0.0F;
                    if (p > 0.56F && p < 0.80F) {
                        float d = (p - 0.56F) * 14.0F;
                        shudder = Mth.sin(d * 2.4F) * (float) Math.exp(-d * 0.60F);
                    }
                    pitchX = (Mth.lerp(wind, 0.0F, Mth.lerp(sFlow, 36.0F, -62.0F)) + shudder * 6.0F) * env;
                    rollZ  = Mth.lerp(wind, 0.0F, Mth.lerp(sFlow, -8.0F,   8.0F)) * env;
                }
            }
            case SPEAR, PIKE -> {
                float env = smoother(p / 0.22F) * (1.0F - smoother((p - 0.68F) / 0.32F));
                if (variant == 2 || weapon == NpcWeaponStyle.PIKE) {
                    // Smoothly blend from carry pitch to -45° stab (zero click/snap!).
                    pitchX = Mth.lerp(env, baseSpearPitch, -45.0F);
                } else {
                    // Spear slashes: smoothly ease out of carry pitch so the arm roll does all the work.
                    pitchX = Mth.lerp(env, baseSpearPitch, 0.0F);
                }
            }
            default -> { return; }
        }

        if (isPolearm(a)) {
            pitchX = Mth.lerp(engagement(a), restPitch(a), pitchX);
        }
        if (Math.abs(pitchX) > 0.1F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchX));
        }
        if (Math.abs(rollZ) > 0.1F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(rollZ * side));
        }
    }

    // ── Two-Handed Weapons ────────────────────────────────────────────────────

    /** Arm angle of a polearm held upright. */
    private static final float REST_ARM_X = -1.0F;
    /** Weapon tilt (degrees) that stands the haft straight up at that arm angle. */
    private static final float REST_PITCH = 100.0F + REST_ARM_X * Mth.RAD_TO_DEG;

    private static float restPitch(HumanoidAnimState a) {
        return REST_PITCH * (1.0F - smoother(a.climbBlend));
    }

    private static boolean isTwoHanded(HumanoidAnimState a, NpcWeaponStyle weapon) {
        return a.grip > 0.0F && weapon != NpcWeaponStyle.FIST && weapon != NpcWeaponStyle.BOW;
    }

    /** Pike, halberd and poleaxe are the weapons with a grip of 4 or more in WeaponHands. */
    private static boolean isPolearm(HumanoidAnimState a) {
        return a.grip >= 4.0F;
    }

    /** 0 at rest, 1 in the middle of an attack or while chopping. */
    private static float engagement(HumanoidAnimState a) {
        float p = a.customAttackProgress;
        float attack = (p < 0.0F || p > 1.0F) ? 0.0F
                : smoother(p / 0.20F) * (1.0F - smoother((p - 0.72F) / 0.28F));
        return Math.max(attack, smoother(a.chopBlend));
    }

    private static void poseTwoHanded(HumanoidModel<?> model, HumanoidRenderState s, HumanoidAnimState a,
                                      NpcWeaponStyle weapon, float weight) {
        boolean leftHanded = s.mainArm == HumanoidArm.LEFT;
        ModelPart main = leftHanded ? model.leftArm : model.rightArm;
        ModelPart off  = leftHanded ? model.rightArm : model.leftArm;
        float side = leftHanded ? -1.0F : 1.0F;

        float engaged = engagement(a);
        float ready = (1.0F - engaged) * weight;    // how much of the resting stance to use
        float bob = Mth.cos(a.groundGaitPhase * 2.0F) * 0.04F * a.groundSpeed;
        boolean polearm = isPolearm(a);

        if (polearm) {
            // arm out to the side, haft standing upright, one hand
            main.xRot = Mth.lerp(ready, main.xRot, REST_ARM_X);
            main.yRot = Mth.lerp(ready, main.yRot, side * 0.35F);
            main.zRot = Mth.lerp(ready, main.zRot, 0.0F);
        } else {
            // out in front, a little higher when moving
            float forward = Mth.lerp(smoother(a.groundSpeed), -0.80F, -1.05F) + bob;
            main.xRot = Mth.lerp(ready, main.xRot, forward);
            main.yRot = Mth.lerp(ready, main.yRot, model.body.yRot - side * 0.55F);
            main.zRot = Mth.lerp(ready, main.zRot, side * 0.05F);
        }

        // a resting polearm leaves the other arm free to swing normally
        float hold = (polearm ? engaged : 1.0F) * weight;
        if (hold > 0.001F) {
            reachForWeapon(main, off, side, Math.min(a.grip, 3.0F), hold);
        }
    }

    /** Turns the other arm toward a point on the grip, just behind the main hand. */
    private static void reachForWeapon(ModelPart main, ModelPart off, float side, float back, float weight) {
        float x = -side;
        float y = 9.0F - back * 0.17F;
        float z = back * 0.98F;

        // main arm rotation: Rx, then Ry, then Rz
        float y1 = y * Mth.cos(main.xRot) - z * Mth.sin(main.xRot);
        float z1 = y * Mth.sin(main.xRot) + z * Mth.cos(main.xRot);
        float x2 = x * Mth.cos(main.yRot) + z1 * Mth.sin(main.yRot);
        float z2 = -x * Mth.sin(main.yRot) + z1 * Mth.cos(main.yRot);
        float x3 = x2 * Mth.cos(main.zRot) - y1 * Mth.sin(main.zRot);
        float y3 = x2 * Mth.sin(main.zRot) + y1 * Mth.cos(main.zRot);

        float handX = main.x + x3, handY = main.y + y3, handZ = main.z + z2;

        // The shoulder may move a little, but only in toward the chest and forward, so it never comes off.
        off.x -= side * 2.0F * weight;
        off.z += Mth.clamp(handZ - off.z, -2.5F, 0.0F) * weight;

        float dx = handX - off.x, dy = handY - off.y, dz = handZ - off.z;
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.001F) return;
        dx /= length;
        dy /= length;
        dz /= length;

        float swing = (float) Math.acos(Mth.clamp(dy, -1.0F, 1.0F));
        boolean overhead = dz > 0.0F && dy < 0.0F;
        float xRot = overhead ? swing - Mth.TWO_PI : -swing;
        float yRot = overhead ? (float) Math.atan2(dx, dz) : (float) Math.atan2(-dx, -dz);

        off.xRot = Mth.rotLerpRad(weight, off.xRot, xRot);
        off.yRot = Mth.rotLerpRad(weight, off.yRot, yRot);
        off.zRot = Mth.rotLerpRad(weight, off.zRot, 0.0F);
    }

    // ── Bow Animation (Draw / Aim / Loose / Recoil) ───────────────────────────

    private static float applyBowAttack(PoseRig r, HumanoidRenderState s, HumanoidAnimState a, float ride, float age) {
        float draw;
        float recoil;
        float weight;

        if (a.bowDrawProgress > 0.001F || a.bowReleaseRecoil > 0.001F) {
            draw   = Mth.clamp(a.bowDrawProgress, 0.0F, 1.0F);
            recoil = Mth.clamp(a.bowReleaseRecoil, 0.0F, 1.0F);
            weight = Math.max(smoother(draw / 0.18F), smoother(recoil / 0.28F));
        } else {
            float p = Mth.clamp(a.customAttackProgress, 0.0F, 1.0F);
            weight = smoother(p / 0.18F) * (1.0F - smoother((p - 0.80F) / 0.20F));
            draw   = smoother(p / 0.56F) * (1.0F - smoother((p - 0.70F) / 0.12F));
            recoil = Mth.sin(Mth.clamp((p - 0.68F) / 0.22F, 0.0F, 1.0F) * Mth.PI);
        }

        if (weight <= 0.001F) return 0.0F;

        final float pitch = Mth.clamp(s.xRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
        final float tremor = (draw > 0.82F) ? Mth.sin(age * 1.8F) * 0.016F * (draw - 0.82F) / 0.18F : 0.0F;

        float stanceY = 0.58F * (0.5F + 0.5F * draw) - 0.10F * recoil;
        r.bodyY = Mth.lerp(weight, r.bodyY, stanceY);
        r.bodyX = Mth.lerp(weight, r.bodyX, 0.04F - 0.075F * recoil);

        float bowArmX = -Mth.HALF_PI + pitch + tremor - 0.10F * recoil;
        r.armLX = Mth.lerp(weight, r.armLX, bowArmX);
        r.armLY = Mth.lerp(weight, r.armLY, 0.12F);
        r.armLZ = Mth.lerp(weight, r.armLZ, 0.0F);

        float strArmX = -Mth.HALF_PI + pitch - 0.04F + 0.16F * recoil;
        float strArmY = -0.36F - 0.12F * draw - 0.22F * recoil;
        float strArmZ =  0.04F + 0.16F * recoil;
        r.armRX = Mth.lerp(weight, r.armRX, strArmX);
        r.armRY = Mth.lerp(weight, r.armRY, strArmY);
        r.armRZ = Mth.lerp(weight, r.armRZ, strArmZ);
        r.armROffZ += (draw * 2.1F + recoil * 1.3F) * weight;

        r.headY = Mth.lerp(weight, r.headY, -stanceY * 0.95F);
        r.headX = Mth.lerp(weight, r.headX, pitch - 0.03F);

        if (ride < 0.5F) {
            float l = weight * (1.0F - ride);
            r.legRX +=  0.18F * l;
            r.legLX += -0.20F * l;
            r.legRY +=  0.22F * l;
            r.legLY += -0.22F * l;
        }
        return weight * 0.85F;
    }

    // ── Hip-Pivot Commit (Exact Rz * Ry * Rx Matching ModelPart) ──────────────

    private static void commitToModel(PoseRig r, ModelPart head, ModelPart body,
                                      ModelPart rightArm, ModelPart leftArm,
                                      ModelPart rightLeg, ModelPart leftLeg) {
        final float cz = Mth.cos(r.bodyZ), sz = Mth.sin(r.bodyZ);
        final float cy = Mth.cos(r.bodyY), sy = Mth.sin(r.bodyY);
        final float cx = Mth.cos(r.bodyX), sx = Mth.sin(r.bodyX);

        float neckX = transformX(0.0F, -HIP_Y_DEFAULT, 0.0F, cx, sx, cy, sy, cz, sz);
        float neckY = transformY(0.0F, -HIP_Y_DEFAULT, 0.0F, cx, sx, cy, sy, cz, sz) + r.hipY;
        float neckZ = transformZ(0.0F, -HIP_Y_DEFAULT, 0.0F, cx, sx, cy, sy, cz, sz) + r.hipZ;

        body.x = neckX;
        body.y = neckY;
        body.z = neckZ;
        body.xRot = r.bodyX;
        body.yRot = r.bodyY;
        body.zRot = r.bodyZ;

        head.x = neckX;
        head.y = neckY;
        head.z = neckZ;
        head.xRot = r.headX + r.bodyX * 0.28F;
        head.yRot = r.headY + r.bodyY;
        head.zRot = r.headZ + r.bodyZ * 0.45F;

        float rLocalY = SHOULDER_Y - HIP_Y_DEFAULT;
        rightArm.x = transformX(-SHOULDER_X + r.armROffX, rLocalY + r.armROffY, r.armROffZ, cx, sx, cy, sy, cz, sz);
        rightArm.y = transformY(-SHOULDER_X + r.armROffX, rLocalY + r.armROffY, r.armROffZ, cx, sx, cy, sy, cz, sz) + r.hipY;
        rightArm.z = transformZ(-SHOULDER_X + r.armROffX, rLocalY + r.armROffY, r.armROffZ, cx, sx, cy, sy, cz, sz) + r.hipZ;
        rightArm.xRot = r.armRX;
        rightArm.yRot = r.armRY + r.bodyY;
        rightArm.zRot = r.armRZ + r.bodyZ * 0.35F;

        leftArm.x = transformX(SHOULDER_X + r.armLOffX, rLocalY + r.armLOffY, r.armLOffZ, cx, sx, cy, sy, cz, sz);
        leftArm.y = transformY(SHOULDER_X + r.armLOffX, rLocalY + r.armLOffY, r.armLOffZ, cx, sx, cy, sy, cz, sz) + r.hipY;
        leftArm.z = transformZ(SHOULDER_X + r.armLOffX, rLocalY + r.armLOffY, r.armLOffZ, cx, sx, cy, sy, cz, sz) + r.hipZ;
        leftArm.xRot = r.armLX;
        leftArm.yRot = r.armLY + r.bodyY;
        leftArm.zRot = r.armLZ + r.bodyZ * 0.35F;

        rightLeg.x = -1.9F;
        rightLeg.y = r.hipY;
        rightLeg.z = r.hipZ;
        rightLeg.xRot = r.legRX;
        rightLeg.yRot = r.legRY;
        rightLeg.zRot = r.legRZ;

        leftLeg.x = 1.9F;
        leftLeg.y = r.hipY;
        leftLeg.z = r.hipZ;
        leftLeg.xRot = r.legLX;
        leftLeg.yRot = r.legLY;
        leftLeg.zRot = r.legLZ;
    }

    private static float transformX(float vx, float vy, float vz,
                                    float cx, float sx, float cy, float sy, float cz, float sz) {
        float y1 = vy * cx - vz * sx;
        float z1 = vy * sx + vz * cx;
        float x2 = vx * cy + z1 * sy;
        return x2 * cz - y1 * sz;
    }

    private static float transformY(float vx, float vy, float vz,
                                    float cx, float sx, float cy, float sy, float cz, float sz) {
        float y1 = vy * cx - vz * sx;
        float z1 = vy * sx + vz * cx;
        float x2 = vx * cy + z1 * sy;
        return x2 * sz + y1 * cz;
    }

    private static float transformZ(float vx, float vy, float vz,
                                    float cx, float sx, float cy, float sy, float cz, float sz) {
        float z1 = vy * sx + vz * cx;
        return -vx * sy + z1 * cy;
    }

    private static void applyFallbackPose(HumanoidModel<?> m, HumanoidRenderState s) {
        float targetYaw   = Mth.clamp(s.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD;
        float targetPitch = Mth.clamp(s.xRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
        m.head.yRot = targetYaw;
        m.head.xRot = targetPitch;
    }

    // ── C2-Continuous Easing Helpers ──────────────────────────────────────────

    /** Ken Perlin's smootherstep: zero 1st AND 2nd derivative at both endpoints. */
    private static float smoother(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
    }

    private static float easeInOutCubic(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x < 0.5F
                ? 4.0F * x * x * x
                : 1.0F - (float) Math.pow(-2.0F * x + 2.0F, 3.0) * 0.5F;
    }

    // ── Mutable Pose Accumulator ──────────────────────────────────────────────

    private static final class PoseRig {
        float hipY = HIP_Y_DEFAULT;
        float hipZ = 0.0F;

        float bodyX, bodyY, bodyZ;
        float headX, headY, headZ;

        float armRX, armRY, armRZ;
        float armLX, armLY, armLZ;
        float armROffX, armROffY, armROffZ;
        float armLOffX, armLOffY, armLOffZ;

        float legRX, legRY, legRZ;
        float legLX, legLY, legLZ;

        void mirror() {
            bodyY = -bodyY;
            bodyZ = -bodyZ;
            headY = -headY;
            headZ = -headZ;

            float t;
            t = armRX; armRX = armLX; armLX = t;
            t = armRY; armRY = -armLY; armLY = -t;
            t = armRZ; armRZ = -armLZ; armLZ = -t;

            t = armROffX; armROffX = -armLOffX; armLOffX = -t;
            t = armROffY; armROffY = armLOffY; armLOffY = t;
            t = armROffZ; armROffZ = armLOffZ; armLOffZ = t;

            t = legRX; legRX = legLX; legLX = t;
            t = legRY; legRY = -legLY; legLY = -t;
            t = legRZ; legRZ = -legLZ; legLZ = -t;
        }

        void lerp(PoseRig o, float t) {
            if (t <= 0.0F) return;
            if (t >= 1.0F) {
                hipY = o.hipY; hipZ = o.hipZ;
                bodyX = o.bodyX; bodyY = o.bodyY; bodyZ = o.bodyZ;
                headX = o.headX; headY = o.headY; headZ = o.headZ;
                armRX = o.armRX; armRY = o.armRY; armRZ = o.armRZ;
                armLX = o.armLX; armLY = o.armLY; armLZ = o.armLZ;
                armROffX = o.armROffX; armROffY = o.armROffY; armROffZ = o.armROffZ;
                armLOffX = o.armLOffX; armLOffY = o.armLOffY; armLOffZ = o.armLOffZ;
                legRX = o.legRX; legRY = o.legRY; legRZ = o.legRZ;
                legLX = o.legLX; legLY = o.legLY; legLZ = o.legLZ;
                return;
            }
            hipY = Mth.lerp(t, hipY, o.hipY);
            hipZ = Mth.lerp(t, hipZ, o.hipZ);

            bodyX = Mth.lerp(t, bodyX, o.bodyX);
            bodyY = Mth.lerp(t, bodyY, o.bodyY);
            bodyZ = Mth.lerp(t, bodyZ, o.bodyZ);

            headX = Mth.lerp(t, headX, o.headX);
            headY = Mth.lerp(t, headY, o.headY);
            headZ = Mth.lerp(t, headZ, o.headZ);

            armRX = Mth.lerp(t, armRX, o.armRX);
            armRY = Mth.lerp(t, armRY, o.armRY);
            armRZ = Mth.lerp(t, armRZ, o.armRZ);

            armLX = Mth.lerp(t, armLX, o.armLX);
            armLY = Mth.lerp(t, armLY, o.armLY);
            armLZ = Mth.lerp(t, armLZ, o.armLZ);

            armROffX = Mth.lerp(t, armROffX, o.armROffX);
            armROffY = Mth.lerp(t, armROffY, o.armROffY);
            armROffZ = Mth.lerp(t, armROffZ, o.armROffZ);

            armLOffX = Mth.lerp(t, armLOffX, o.armLOffX);
            armLOffY = Mth.lerp(t, armLOffY, o.armLOffY);
            armLOffZ = Mth.lerp(t, armLOffZ, o.armLOffZ);

            legRX = Mth.lerp(t, legRX, o.legRX);
            legRY = Mth.lerp(t, legRY, o.legRY);
            legRZ = Mth.lerp(t, legRZ, o.legRZ);

            legLX = Mth.lerp(t, legLX, o.legLX);
            legLY = Mth.lerp(t, legLY, o.legLY);
            legLZ = Mth.lerp(t, legLZ, o.legLZ);
        }
    }
}
