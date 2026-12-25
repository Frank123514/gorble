package net.got.event.entity.client.npc.smallfolk;

import net.got.GotMod;
import net.got.event.entity.npc.NpcWeaponStyle;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

/**
 * Shared procedural animation inputs read by {@link SmallfolkAnimator} for both
 * Smallfolk NPCs and players ({@code AvatarRenderState} via NeoForge render data).
 */
public final class HumanoidAnimState {

    public static final ContextKey<HumanoidAnimState> KEY =
            new ContextKey<>(Identifier.fromNamespaceAndPath(GotMod.MODID, "humanoid_anim_state"));

    // Per-entity identity / deterministic variation
    public float entitySeed;
    public int talkStyle;

    // Ground locomotion
    public float groundGaitPhase;
    public float groundSpeed;
    public float runBlend;

    // Airborne / jump
    public float jumpBlend;
    public float verticalVelocity;

    // Ladder climbing
    public float climbBlend;
    public float climbPhase;
    public float climbDirection; // +1 up, -1 down, 0 holding

    // Mounted / seated
    public float rideBlend;
    public boolean isRidingHorse;
    public float mountSpeed;

    // Conversational talking (NPCs)
    public boolean isTalking;
    public float talkBlend;
    public float talkTime;

    // Combat / weapons
    public NpcWeaponStyle weaponStyle = NpcWeaponStyle.FIST;
    public boolean hasOffhandShield;
    /** 0 = one-handed, otherwise where the rear hand sits on the haft. */
    public float grip;
    /** 0..1 progress through the active weapon attack, or -1 when idle. */
    public float customAttackProgress = -1.0F;
    /** Alternates 0 / 1 per attack for combos. */
    public int attackVariant;
    /** 0..1 bow draw intensity when actively drawing a bow. */
    public float bowDrawProgress;
    /** 0..1 crisp snap-back recoil right after loosing an arrow. */
    public float bowReleaseRecoil;

    /** Smooth 0..1 blend and continuous phase when actively chopping wood with an axe. */
    public float chopBlend;
    public float chopPhase;

    /** True for players (whose renderer already applies a -2px crouch offset). */
    public boolean isPlayer;

    public static HumanoidAnimState fromSmallfolk(SmallfolkRenderState s) {
        HumanoidAnimState a = new HumanoidAnimState();
        a.entitySeed           = s.entitySeed;
        a.talkStyle            = s.talkStyle;
        a.groundGaitPhase      = s.groundGaitPhase;
        a.groundSpeed          = s.groundSpeed;
        a.runBlend             = s.runBlend;
        a.jumpBlend            = s.jumpBlend;
        a.verticalVelocity     = s.verticalVelocity;
        a.climbBlend           = s.climbBlend;
        a.climbPhase           = s.climbPhase;
        a.climbDirection       = s.climbDirection;
        a.rideBlend            = s.rideBlend;
        a.isRidingHorse        = s.isRidingHorse;
        a.mountSpeed           = s.mountSpeed;
        a.isTalking            = s.isTalking;
        a.talkBlend            = s.talkBlend;
        a.talkTime             = s.talkTime;
        a.weaponStyle          = s.weaponStyle != null ? s.weaponStyle : NpcWeaponStyle.FIST;
        a.hasOffhandShield     = s.hasOffhandShield;
        a.grip                 = s.grip;
        a.customAttackProgress = s.customAttackProgress;
        a.attackVariant        = s.attackVariant;
        a.bowDrawProgress      = s.bowDrawProgress;
        a.bowReleaseRecoil     = s.bowReleaseRecoil;
        a.isPlayer             = false;
        return a;
    }
}
