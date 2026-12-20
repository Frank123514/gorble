package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.ShepherdAttachments;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * AI goal for sheep belonging to a shepherd NPC so they stay near and follow him as he roams.
 */
public class FollowShepherdGoal extends Goal {

    private final Mob animal;
    private final double speedModifier;
    private final float startDistance;
    private final float stopDistance;
    private final float maxFollowDistance;

    private @Nullable SmallfolkEntity shepherd;
    private int timeToRecalcPath;

    public FollowShepherdGoal(Mob animal, double speedModifier, float stopDistance, float startDistance, float maxFollowDistance) {
        this.animal = animal;
        this.speedModifier = speedModifier;
        this.stopDistance = stopDistance;
        this.startDistance = startDistance;
        this.maxFollowDistance = maxFollowDistance;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private @Nullable SmallfolkEntity resolveShepherd() {
        UUID uuid = ShepherdAttachments.getShepherd(animal);
        if (uuid == null || !(animal.level() instanceof ServerLevel serverLevel)) return null;

        Entity target = serverLevel.getEntity(uuid);
        if (target == null) return null;
        if (!target.isAlive() || !(target instanceof SmallfolkEntity sf)
                || sf.getOccupation() != NpcOccupation.SHEPHERD) {
            ShepherdAttachments.clearShepherd(animal);
            return null;
        }
        return sf;
    }

    @Override
    public boolean canUse() {
        SmallfolkEntity found = resolveShepherd();
        if (found == null) return false;
        double distSq = animal.distanceToSqr(found);
        if (distSq < (double) (startDistance * startDistance)
                || distSq > (double) (maxFollowDistance * maxFollowDistance)) {
            return false;
        }
        this.shepherd = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (shepherd == null || !shepherd.isAlive()
                || shepherd.getOccupation() != NpcOccupation.SHEPHERD) {
            return false;
        }
        double distSq = animal.distanceToSqr(shepherd);
        return distSq > (double) (stopDistance * stopDistance)
                && distSq <= (double) (maxFollowDistance * maxFollowDistance)
                && !animal.getNavigation().isDone();
    }

    @Override
    public void start() {
        timeToRecalcPath = 0;
    }

    @Override
    public void stop() {
        shepherd = null;
        animal.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (shepherd == null) return;
        animal.getLookControl().setLookAt(shepherd, 10.0F, animal.getMaxHeadXRot());
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = adjustedTickDelay(10);
            animal.getNavigation().moveTo(shepherd, speedModifier);
        }
    }
}
