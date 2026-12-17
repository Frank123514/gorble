package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * In the morning an NPC that slept on an upper floor climbs back down the ladder to its home's ground level,
 * so it doesn't spend the whole day upstairs (ground pathfinding can't use ladders on its own).
 */
public final class LeaveUpperFloorGoal extends Goal {

    private static final int MIN_HEIGHT_ABOVE_HOME = 3;

    private final SmallfolkEntity npc;
    private @Nullable LadderClimb climb;
    private long nextTryTick;

    public LeaveUpperFloorGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level)) return false;
        BlockPos home = npc.getHome();
        if (home == null || npc.isSleeping() || npc.isTalking() || SmallfolkEntity.isNight(level)) return false;
        if (npc.getBlockY() - home.getY() < MIN_HEIGHT_ABOVE_HOME || !npc.onGround()) return false;

        long now = level.getGameTime();
        if (now < nextTryTick) return false;
        nextTryTick = now + 100;

        climb = LadderClimb.find(npc, level, npc.blockPosition(), home.getY(), false);
        return climb != null;
    }

    @Override
    public boolean canContinueToUse() {
        return climb != null && !npc.isTalking()
                && climb.state() != LadderClimb.State.DONE && climb.state() != LadderClimb.State.FAILED;
    }

    @Override
    public void tick() {
        if (climb != null) climb.tick();
    }

    @Override
    public void stop() {
        climb = null;
        npc.getNavigation().stop();
    }
}
