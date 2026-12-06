package net.got.event.entity.client.stag;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class StagRenderState extends LivingEntityRenderState {

    /** Gait phase in radians, accumulated from distance travelled so hooves match ground speed. */
    public float gaitPhase;

    /** 0 = walk gait, 1 = gallop. Smoothed on the entity. */
    public float runBlend;

    public int variant;
}
