package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * In the morning an NPC that slept on an upper floor climbs back down a reachable ladder
 * to its home's ground level so it doesn't spend the whole day trapped upstairs.
 */
public final class LeaveUpperFloorGoal extends Goal {

    private static final int MIN_HEIGHT_ABOVE_HOME = 2;
    private static final long LADDER_BLACKLIST_TICKS = 300L;

    private final SmallfolkEntity npc;
    private @Nullable LadderClimb climb;
    private long nextTryTick;
    private final Map<Long, Long> badLadders = new HashMap<>();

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
        nextTryTick = now + 80;
        badLadders.entrySet().removeIf(e -> now >= e.getValue());

        climb = LadderClimb.find(npc, level, npc.blockPosition(), home.getY(), false, new HashSet<>(badLadders.keySet()));
        return climb != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(npc.level() instanceof ServerLevel level) || climb == null) return false;
        BlockPos home = npc.getHome();
        if (home != null && npc.getBlockY() <= home.getY() + 1 && npc.onGround()) return false;
        return !npc.isTalking() && !SmallfolkEntity.isNight(level)
                && climb.state() != LadderClimb.State.DONE && climb.state() != LadderClimb.State.FAILED;
    }

    @Override
    public void tick() {
        if (climb == null || !(npc.level() instanceof ServerLevel level)) return;
        climb.tick();
        if (climb.state() == LadderClimb.State.FAILED) {
            BlockPos b = climb.bottom();
            badLadders.put(BlockPos.asLong(b.getX(), 0, b.getZ()), level.getGameTime() + LADDER_BLACKLIST_TICKS);
            nextTryTick = level.getGameTime() + 100;
        }
    }

    @Override
    public void stop() {
        if (climb != null) {
            climb.cancel();
            climb = null;
        }
        npc.getNavigation().stop();
    }
}
