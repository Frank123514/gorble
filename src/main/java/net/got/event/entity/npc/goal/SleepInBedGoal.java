package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * At night an NPC that has a home walks back to it, picks the nearest free bed it can find around there and
 * sleeps in it until morning. Any bed will do, it does not have to be "theirs".
 */
public final class SleepInBedGoal extends Goal {

    /** How far around the home to look for a bed. */
    private static final int SEARCH_RADIUS = 24;
    private static final int SEARCH_HEIGHT = 6;
    private static final int GIVE_UP_AFTER_TICKS = 1200;
    /** Walking speed to bed: brisk, they are heading in for the night. */
    private static final double BED_SPEED = 1.3;

    private final SmallfolkEntity npc;
    private @Nullable BlockPos bed;
    private int walkTicks;
    private @Nullable LadderClimb climb;   // when the bed is on another floor
    private boolean failed;
    private long nextSearchTick;

    public SleepInBedGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level)) return false;
        if (npc.getHome() == null || npc.isTalking() || npc.isSleeping()) return false;
        if (!SmallfolkEntity.isNight(level)) return false;

        long now = level.getGameTime();
        if (now < nextSearchTick) return false;

        failed = false;
        climb = null;
        bed = chooseBed(level);
        // go straight away when there is a bed; only a failed search waits before trying again
        if (bed == null) nextSearchTick = now + 60 + npc.getRandom().nextInt(60);
        return bed != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(npc.level() instanceof ServerLevel level) || bed == null) return false;
        if (!SmallfolkEntity.isNight(level) || npc.isTalking() || npc.hurtTime > 0) return false;
        if (npc.isSleeping()) return true;
        if (failed || walkTicks > GIVE_UP_AFTER_TICKS) return false;
        return isFreeBed(level.getBlockState(bed));
    }

    @Override
    public void start() {
        walkTicks = 0;
        if (climb == null) walkToBed();
    }

    @Override
    public void tick() {
        if (bed == null) return;
        if (npc.isSleeping()) {
            npc.getNavigation().stop();
            return;
        }

        walkTicks++;

        // bed on another floor: take the ladder first, then walk to the bed
        if (climb != null) {
            climb.tick();
            if (climb.state() == LadderClimb.State.DONE) {
                climb = null;
                walkToBed();
            } else if (climb.state() == LadderClimb.State.FAILED) {
                failed = true;
                nextSearchTick = npc.level().getGameTime() + 200;
            }
            return;
        }

        double dist = npc.distanceToSqr(bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5);
        if (dist <= 2.25) {
            npc.getNavigation().stop();
            npc.startSleeping(bed);
        } else if (npc.getNavigation().isDone() || walkTicks % 40 == 0) {
            walkToBed();
        }
    }

    @Override
    public void stop() {
        if (npc.isSleeping()) npc.stopSleeping();
        npc.getNavigation().stop();
        bed = null;
        climb = null;
    }

    private void walkToBed() {
        if (bed != null) {
            npc.getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, BED_SPEED);
        }
    }

    private static boolean isFreeBed(BlockState state) {
        return state.getBlock() instanceof BedBlock
                && state.getValue(BedBlock.PART) == BedPart.HEAD
                && !state.getValue(BedBlock.OCCUPIED);
    }

    /**
     * Picks the nearest free bed (head part) around the home that the NPC can actually get to: on its own floor,
     * or on another floor with a ladder in between (stored in {@link #climb}). Never touches unloaded chunks.
     */
    private @Nullable BlockPos chooseBed(ServerLevel level) {
        BlockPos home = npc.getHome();
        if (home == null) return null;

        List<BlockPos> beds = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                int x = home.getX() + dx;
                int z = home.getZ() + dz;
                if (!level.hasChunkAt(pos.set(x, home.getY(), z))) continue;
                for (int dy = -SEARCH_HEIGHT; dy <= SEARCH_HEIGHT; dy++) {
                    pos.set(x, home.getY() + dy, z);
                    if (isFreeBed(level.getBlockState(pos))) beds.add(pos.immutable());
                }
            }
        }
        beds.sort(Comparator.comparingDouble(b -> npc.distanceToSqr(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5)));

        int tested = 0;
        for (BlockPos candidate : beds) {
            int dy = candidate.getY() - npc.getBlockY();
            if (Math.abs(dy) < 2) { climb = null; return candidate; }      // same floor
            if (++tested > 6) break;
            LadderClimb route = LadderClimb.find(npc, level, candidate, candidate.getY(), dy > 0);
            if (route != null) { climb = route; return candidate; }
        }
        return null;
    }
}
