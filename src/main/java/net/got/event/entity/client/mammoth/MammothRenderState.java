package net.got.event.entity.client.mammoth;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class MammothRenderState extends LivingEntityRenderState {

    /** Gait phase in radians, accumulated from distance travelled so feet match ground speed. */
    public float gaitPhase;

    /** 0 = walk gait, 1 = charging run. Smoothed on the entity. */
    public float runBlend;

    /** 0..1 progress through the attack, or -1 when not attacking. */
    public float attackProgress = -1.0F;

    public boolean hasGiantRider;
}
