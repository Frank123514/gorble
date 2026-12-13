package net.got.event.entity.client.giant;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class GiantRenderState extends LivingEntityRenderState {

    public boolean isAttacking;
    public boolean isRoaring;
    public boolean isEnraged;
    public boolean isMoving;
    public boolean isSprinting;
    public boolean isDeadOrDying;
    public boolean isMounting;
    public boolean isRiding;

    /** Ticks since the current smash began (incl. partial tick), or -1 when not swinging. */
    public float attackTime = -1F;

    /** Ticks since the roar began (incl. partial tick), or -1 when not roaring. */
    public float roarTime = -1F;

    /** Ticks since the mount-climb began (incl. partial tick), or -1 when not mounting. */
    public float mountTime = -1F;

    /** 0 while alive, rises to 1 over the 20-tick death sequence. */
    public float deathProgress = 0F;
}
