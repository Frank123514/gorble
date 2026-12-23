package net.got.event.entity.npc.goal;

import net.got.combat.DelayedStrike;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public final class GotMeleeAttackGoal extends MeleeAttackGoal {

    private final SmallfolkEntity smallfolk;
    private final DelayedStrike strike = new DelayedStrike();

    public GotMeleeAttackGoal(SmallfolkEntity entity, double speedMultiplier) {
        super(entity, speedMultiplier,  true);
        this.smallfolk = entity;
    }

    /** Start the swing now; the damage follows when the weapon connects. */
    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (strike.isPending() || !canPerformAttack(target)) return;
        resetAttackCooldown();
        strike.begin(target, smallfolk.startAttackAnimation());
    }

    @Override
    public void tick() {
        strike.tick(mob);
        super.tick();
    }

    @Override
    public void stop() {
        super.stop();
        strike.cancel();
    }
}
