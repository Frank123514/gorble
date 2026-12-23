package net.got.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Holds back a mob's melee damage until the frame of its attack animation that makes contact. Server side. */
public final class DelayedStrike {

    private LivingEntity target;
    private int ticksLeft;
    private boolean landing;

    public boolean isPending() { return target != null; }

    /** True while the delayed hit is being dealt, so an overridden doHurtTarget can tell it from a new attack. */
    public boolean isLanding() { return landing; }

    public void begin(LivingEntity victim, int delayTicks) {
        target = victim;
        ticksLeft = delayTicks;
    }

    public void cancel() { target = null; }

    /** Call once per server tick. The hit only lands if the target is still in reach and in sight. */
    public void tick(Mob attacker) {
        if (target == null || --ticksLeft > 0) return;
        LivingEntity victim = target;
        target = null;
        if (attacker.isAlive() && victim.isAlive() && attacker.level() instanceof ServerLevel level
                && attacker.isWithinMeleeAttackRange(victim) && attacker.getSensing().hasLineOfSight(victim)) {
            landing = true;
            try {
                attacker.doHurtTarget(level, victim);
            } finally {
                landing = false;
            }
        }
    }
}
