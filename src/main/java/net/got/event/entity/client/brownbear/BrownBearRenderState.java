package net.got.event.entity.client.brownbear;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class BrownBearRenderState extends LivingEntityRenderState {

    /** Gait phase in radians, accumulated from distance travelled so paws match ground speed. */
    public float gaitPhase;

    /** 0 = walk gait, 1 = gallop. Smoothed on the entity. */
    public float runBlend;

    /** 0..1 smoothed blend for standing/rearing on hind legs. */
    public float standAmount;

    /** Ticks since standing started (for roar/paw sway). */
    public float standTime;

    /** 0..1 progress through the swipe/bite attack, or -1 when not attacking. */
    public float attackProgress = -1.0F;
}
