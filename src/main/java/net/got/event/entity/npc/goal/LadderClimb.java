package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Ground pathfinding never plans a route up or down a ladder, so this walks an NPC through one by hand:
 * walk to the foot of the ladder, climb, step off at the top (or the reverse going down). It is a small state
 * machine that a goal drives by calling {@link #tick()} every tick until it reports DONE or FAILED.
 */
public final class LadderClimb {

    public enum State { APPROACH, CLIMB, EXIT, DONE, FAILED }

    private static final int SEARCH_RADIUS = 16;
    private static final int MAX_TICKS = 700;
    /** Horizontal distance from the ladder at which the approach counts as arrived. */
    private static final double ARRIVE_DIST = 2.3;

    private final SmallfolkEntity npc;
    private final BlockPos bottom;
    private final BlockPos top;
    private final Direction facing;
    private final boolean up;
    private final @Nullable BlockPos topExit;
    private State state = State.APPROACH;
    private int ticks;
    private int climbTicks;

    private LadderClimb(SmallfolkEntity npc, BlockPos bottom, BlockPos top, Direction facing, boolean up,
                        @Nullable BlockPos topExit) {
        this.npc = npc;
        this.bottom = bottom;
        this.top = top;
        this.facing = facing;
        this.up = up;
        this.topExit = topExit;
    }

    public State state() { return state; }

    /**
     * Finds the ladder nearest {@code near} that joins the NPC's floor with {@code targetY}.
     * {@code up} = the target is above the NPC. Null when there is no usable ladder.
     */
    public static @Nullable LadderClimb find(SmallfolkEntity npc, ServerLevel level, BlockPos near, int targetY, boolean up) {
        int npcY = npc.getBlockY();
        int minY = Math.min(npcY, targetY) - 2;
        int maxY = Math.max(npcY, targetY) + 2;

        Set<Long> seen = new HashSet<>();
        LadderClimb best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                int x = near.getX() + dx;
                int z = near.getZ() + dz;
                if (!level.hasChunkAt(pos.set(x, near.getY(), z))) continue;
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof LadderBlock)) continue;
                    if (!seen.add(BlockPos.asLong(x, 0, z))) continue;   // one candidate per column

                    // extent of this ladder column
                    BlockPos.MutableBlockPos low = pos.mutable();
                    while (level.getBlockState(low.below()).getBlock() instanceof LadderBlock) low.move(Direction.DOWN);
                    BlockPos.MutableBlockPos high = pos.mutable();
                    while (level.getBlockState(high.above()).getBlock() instanceof LadderBlock) high.move(Direction.UP);
                    if (high.getY() - low.getY() < 2) continue;

                    boolean joinsFloors = up
                            ? high.getY() >= targetY - 1 && low.getY() <= npcY + 1
                            : high.getY() >= npcY - 1 && low.getY() <= targetY + 1;
                    if (!joinsFloors) continue;

                    double d = near.distSqr(low);
                    if (d >= bestDist) continue;

                    Direction facing = level.getBlockState(low).getValue(LadderBlock.FACING);
                    BlockPos topPos = high.immutable();
                    BlockPos exit = findExit(level, topPos, facing);
                    if (exit == null) continue;

                    bestDist = d;
                    best = new LadderClimb(npc, low.immutable(), topPos, facing, up, exit);
                }
            }
        }
        return best;
    }

    /** A free, standable tile next to the top of the ladder (where you step on or off the upper floor). */
    private static @Nullable BlockPos findExit(ServerLevel level, BlockPos top, Direction facing) {
        Direction[] order = {facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
        for (Direction dir : order) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos p = top.relative(dir).above(dy);
                if (standable(level, p)) return p;
            }
        }
        return null;
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty();
    }

    public void tick() {
        if (state == State.DONE || state == State.FAILED) return;
        if (++ticks > MAX_TICKS) { state = State.FAILED; return; }

        double cx = bottom.getX() + 0.5;
        double cz = bottom.getZ() + 0.5;
        BlockPos foot = bottom.relative(facing);

        if (up) {
            switch (state) {
                case APPROACH -> {
                    // pathfinding stops up to a block off the target, so "close enough" is a couple of blocks;
                    // the climb phase walks the rest of the way straight into the ladder
                    if (horizontal(bottom) < ARRIVE_DIST && Math.abs(npc.getY() - foot.getY()) < 1.5) {
                        npc.getNavigation().stop();
                        climbTicks = 0;
                        state = State.CLIMB;
                    } else if (ticks % 20 == 1) {
                        npc.getNavigation().moveTo(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, 1.2);
                    }
                }
                case CLIMB -> {
                    climbTicks++;
                    npc.getLookControl().setLookAt(cx, npc.getEyeY(), cz);
                    npc.getMoveControl().setWantedPosition(cx, top.getY() + 1.5, cz, 0.7);
                    if (npc.onClimbable()) npc.getJumpControl().jump();   // jumping while on a ladder is what climbs it
                    if (npc.getY() >= top.getY() + 0.4) state = State.EXIT;
                    else if (climbTicks > 100 && !npc.onClimbable() && npc.getY() < bottom.getY() + 1.0) state = State.FAILED;
                }
                case EXIT -> {
                    if (topExit == null) { state = State.FAILED; return; }
                    npc.getMoveControl().setWantedPosition(topExit.getX() + 0.5, topExit.getY(), topExit.getZ() + 0.5, 0.8);
                    if (npc.onGround() && horizontal(topExit) < 0.6) state = State.DONE;
                }
                default -> { }
            }
        } else {
            double tx = top.getX() + 0.5;
            double tz = top.getZ() + 0.5;
            switch (state) {
                case APPROACH -> {
                    if (topExit == null) { state = State.FAILED; return; }
                    if (horizontal(top) < ARRIVE_DIST && Math.abs(npc.getY() - topExit.getY()) < 1.5) {
                        npc.getNavigation().stop();
                        climbTicks = 0;
                        state = State.CLIMB;
                    } else if (ticks % 20 == 1) {
                        npc.getNavigation().moveTo(topExit.getX() + 0.5, topExit.getY(), topExit.getZ() + 0.5, 1.0);
                    }
                }
                case CLIMB -> {
                    climbTicks++;
                    // walk into the top of the ladder and slide down it
                    npc.getLookControl().setLookAt(tx, npc.getEyeY(), tz);
                    double targetX = npc.onClimbable() ? cx : tx;
                    double targetZ = npc.onClimbable() ? cz : tz;
                    npc.getMoveControl().setWantedPosition(targetX, bottom.getY(), targetZ, 0.5);
                    if (npc.getY() <= bottom.getY() + 0.4 && npc.onGround()) state = State.EXIT;
                    else if (climbTicks > 200) state = State.FAILED;
                }
                case EXIT -> {
                    npc.getMoveControl().setWantedPosition(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, 0.8);
                    if (horizontal(foot) < 0.6) state = State.DONE;
                }
                default -> { }
            }
        }
    }

    private double horizontal(BlockPos p) {
        double dx = npc.getX() - (p.getX() + 0.5);
        double dz = npc.getZ() - (p.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }
}
