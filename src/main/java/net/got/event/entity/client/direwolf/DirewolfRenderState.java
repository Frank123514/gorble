package net.got.event.entity.client.direwolf;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class DirewolfRenderState extends LivingEntityRenderState {

    /** Gait phase in radians, accumulated from distance travelled (so feet match the ground speed). */
    public float gaitPhase;

    /** 0 = walk gait, 1 = gallop. Smoothed on the entity. */
    public float runBlend;

    /** 0..1 smoothed blends. */
    public float sitAmount;
    public float howlAmount;

    /** Ticks since the howl started (for the jaw / head wobble). */
    public float howlTime;

    /** 0..1 progress through the leap, or -1 when not attacking. */
    public float attackProgress = -1.0F;
}
