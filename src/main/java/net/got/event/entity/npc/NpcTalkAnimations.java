package net.got.event.entity.npc;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;

/**
 * Talking animation metadata and legacy compatibility stub.
 * <p>
 * Actual talking motion is now driven smoothly on the client inside
 * {@code SmallfolkAnimator} (full frame-rate conversational cadence with phrase
 * envelopes, pauses, nods, tilts, 4 per-NPC gesture styles, and weapon safety),
 * so the server no longer spams head/gesture synched-data packets every tick.
 */
public final class NpcTalkAnimations {

    /** Number of distinct conversational gesture personalities assigned deterministically per NPC UUID. */
    public static final int STYLE_COUNT = 4;

    private final SmallfolkEntity entity;

    public NpcTalkAnimations(SmallfolkEntity entity) {
        this.entity = entity;
    }

    public void serverTick() {
        // No-op: talking is animated smoothly on the client from SmallfolkEntity#isTalking().
    }

    public float getTalkHeadYaw()   { return entity.getTalkHeadYaw(); }
    public float getTalkHeadPitch() { return entity.getTalkHeadPitch(); }
    public float getTalkGesture()   { return entity.getTalkGesture(); }
}
