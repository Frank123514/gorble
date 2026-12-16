package net.got.event.entity.npc;

import net.got.GotMod;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.goal.FollowShepherdGoal;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.UUID;

/**
 * Hooks up shepherd-following behaviour for sheep (via GoalSelector) and goats (via Brain memory).
 */
@EventBusSubscriber(modid = GotMod.MODID)
public final class ShepherdEvents {

    private static final float START_FOLLOW_DIST = 5.5F;
    private static final float STOP_FOLLOW_DIST  = 3.0F;
    private static final float MAX_FOLLOW_DIST   = 40.0F;
    private static final float FOLLOW_SPEED      = 1.15F;

    private ShepherdEvents() {}

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Sheep sheep)) return;
        if (ShepherdAttachments.getShepherd(sheep) == null) return;

        boolean hasGoal = sheep.goalSelector.getAvailableGoals().stream()
                .anyMatch(wg -> wg.getGoal() instanceof FollowShepherdGoal);
        if (!hasGoal) {
            sheep.goalSelector.addGoal(4, new FollowShepherdGoal(
                    sheep, FOLLOW_SPEED, STOP_FOLLOW_DIST, START_FOLLOW_DIST, MAX_FOLLOW_DIST));
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Goat goat)) return;
        if (!(goat.level() instanceof ServerLevel serverLevel)) return;
        if (goat.tickCount % 15 != 0) return;

        UUID shepherdUuid = ShepherdAttachments.getShepherd(goat);
        if (shepherdUuid == null) return;

        Entity target = serverLevel.getEntity(shepherdUuid);
        if (target == null) return;
        if (!target.isAlive() || !(target instanceof SmallfolkEntity shepherd)
                || shepherd.getOccupation() != NpcOccupation.SHEPHERD) {
            ShepherdAttachments.clearShepherd(goat);
            return;
        }

        double distSq = goat.distanceToSqr(shepherd);
        if (distSq <= START_FOLLOW_DIST * START_FOLLOW_DIST
                || distSq > MAX_FOLLOW_DIST * MAX_FOLLOW_DIST) {
            return;
        }

        Brain<Goat> brain = goat.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.IS_PANICKING)
                || brain.hasMemoryValue(MemoryModuleType.TEMPTING_PLAYER)
                || brain.hasMemoryValue(MemoryModuleType.RAM_TARGET)) {
            return;
        }

        brain.setMemory(MemoryModuleType.WALK_TARGET,
                new WalkTarget(new EntityTracker(shepherd, false), FOLLOW_SPEED, (int) STOP_FOLLOW_DIST));
        brain.setMemory(MemoryModuleType.LOOK_TARGET,
                new EntityTracker(shepherd, true));
    }
}
