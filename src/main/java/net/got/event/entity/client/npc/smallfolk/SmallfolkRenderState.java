package net.got.event.entity.client.npc.smallfolk;

import net.got.event.entity.npc.NpcWeaponStyle;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;

public class SmallfolkRenderState extends HumanoidRenderState {

    public boolean isFemale;
    public boolean isChildNpc;
    public int variant;
    public int variantsPerGender;
    public Identifier texture;

    // ── Per-entity identity / deterministic variation ──────────────────────────
    public float entitySeed;
    public int talkStyle;

    // ── Locomotion (smooth 0..1 blends + continuous phases) ──────────────────
    public float groundGaitPhase;
    public float groundSpeed;
    public float runBlend;

    // ── Vertical / airborne state ────────────────────────────────────────────
    public float jumpBlend;
    public float verticalVelocity;

    // ── Ladder climbing ──────────────────────────────────────────────────────
    public float climbBlend;
    public float climbPhase;
    public float climbDirection; // +1 up, -1 down, 0 holding

    // ── Mounted / seated state ───────────────────────────────────────────────
    public float rideBlend;
    public boolean isRidingHorse;
    public float mountSpeed;

    // ── Talking (100% client-driven smooth conversational animation) ─────────
    public boolean isTalking;
    public float talkBlend;
    public float talkTime;

    // ── Combat / weapons ─────────────────────────────────────────────────────
    public NpcWeaponStyle weaponStyle = NpcWeaponStyle.FIST;
    public boolean hasOffhandShield;
    /** 0 = one-handed, otherwise where the rear hand sits on the haft. */
    public float grip;
    /** Sword or axe resting on the leg; empty when there is none. */
    public final ItemStackRenderState hipWeapon = new ItemStackRenderState();
    public boolean hipWeaponIsAxe;
    /** 0..1 progress through the active weapon attack, or -1 when idle. */
    public float customAttackProgress = -1.0F;
    /** Alternates 0 / 1 per attack for crisp combos. */
    public int attackVariant;
    /** 0..1 bow draw intensity when actively drawing a bow. */
    public float bowDrawProgress;
    /** 0..1 crisp snap-back recoil right after loosing an arrow. */
    public float bowReleaseRecoil;

    // Legacy talk fields retained for compatibility with any external code.
    public float talkHeadYaw;
    public float talkHeadPitch;
    public float talkGesture;
}
