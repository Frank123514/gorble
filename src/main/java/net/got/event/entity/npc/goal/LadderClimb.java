package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reliable ladder navigation state machine for NPCs.
 * <p>
 * Handles path-reachability checks (never picks a ladder behind a solid wall),
 * automatic opening of trapdoors above ladders, smooth centerline climbing
 * (direct velocity instead of unreliable jumping), strict stuck detection,
 * and automatic cleanup of {@link SmallfolkEntity#setClimbingForGoal(boolean)}.
 */
public final class LadderClimb {

    public enum State { APPROACH, CLIMB, EXIT, DONE, FAILED }

    private static final int SEARCH_RADIUS = 16;
    private static final int MAX_TICKS = 500;
    private static final double ARRIVE_DIST = 1.15;
    private static final int STUCK_APPROACH_TICKS = 110;
    private static final int STUCK_CLIMB_TICKS = 60;
    private static final int EXIT_TIMEOUT_TICKS = 60;

    private final SmallfolkEntity npc;
    private final BlockPos bottom;
    private final BlockPos top;
    private final Direction facing;
    private final boolean up;
    private final BlockPos foot;
    private final BlockPos topExit;

    private State state = State.APPROACH;
    private int ticks;
    private int exitTicks;
    private int stuckTicks;
    private double bestProgress = Double.MAX_VALUE;
    private double lastX, lastY, lastZ;

    private LadderClimb(SmallfolkEntity npc, BlockPos bottom, BlockPos top, Direction facing,
                        boolean up, BlockPos foot, BlockPos topExit) {
        this.npc = npc;
        this.bottom = bottom;
        this.top = top;
        this.facing = facing;
        this.up = up;
        this.foot = foot;
        this.topExit = topExit;
        this.lastX = npc.getX();
        this.lastY = npc.getY();
        this.lastZ = npc.getZ();
    }

    public State state() { return state; }
    public BlockPos bottom() { return bottom; }
    public BlockPos top() { return top; }

    /** Cleanly aborts this climb and resets the NPC's climbing flag. */
    public void cancel() {
        npc.setClimbingForGoal(false);
        npc.getNavigation().stop();
        if (state != State.DONE) {
            state = State.FAILED;
        }
    }

    /**
     * Finds the nearest <em>reachable</em> ladder around {@code near} that joins the NPC's floor
     * with {@code targetY}. Returns {@code null} if no walkable, unobstructed ladder exists.
     */
    public static @Nullable LadderClimb find(SmallfolkEntity npc, ServerLevel level, BlockPos near, int targetY, boolean up) {
        return find(npc, level, near, targetY, up, Set.of());
    }

    public static @Nullable LadderClimb find(SmallfolkEntity npc, ServerLevel level, BlockPos near, int targetY,
                                             boolean up, Set<Long> blacklistedColumns) {
        int npcY = npc.getBlockY();
        int minY = Math.min(npcY, targetY) - 2;
        int maxY = Math.max(npcY, targetY) + 2;

        Set<Long> seen = new HashSet<>();
        List<Candidate> candidates = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                int x = near.getX() + dx;
                int z = near.getZ() + dz;
                long colKey = BlockPos.asLong(x, 0, z);
                if (blacklistedColumns.contains(colKey)) continue;
                if (!level.hasChunkAt(pos.set(x, near.getY(), z))) continue;

                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof LadderBlock)) continue;
                    if (!seen.add(colKey)) continue;

                    // Full vertical extent of this ladder column.
                    BlockPos.MutableBlockPos low = pos.mutable();
                    while (level.getBlockState(low.below()).getBlock() instanceof LadderBlock) low.move(Direction.DOWN);
                    BlockPos.MutableBlockPos high = pos.mutable();
                    while (level.getBlockState(high.above()).getBlock() instanceof LadderBlock) high.move(Direction.UP);
                    if (high.getY() - low.getY() < 1) continue;

                    boolean joinsFloors = up
                            ? high.getY() >= targetY - 1 && low.getY() <= npcY + 1
                            : high.getY() >= npcY - 1 && low.getY() <= targetY + 1;
                    if (!joinsFloors) continue;

                    // Ensure shaft itself is passable (allow open/closed trapdoors).
                    if (!isShaftPassable(level, low, high)) continue;

                    Direction facing = level.getBlockState(low).getValue(LadderBlock.FACING);
                    BlockPos bottomPos = low.immutable();
                    BlockPos topPos = high.immutable();

                    BlockPos footPos = findStandableNear(level, bottomPos, facing);
                    BlockPos exitPos = findExit(level, topPos, facing);
                    if (footPos == null || exitPos == null) continue;

                    double d = near.distSqr(up ? bottomPos : topPos);
                    candidates.add(new Candidate(bottomPos, topPos, facing, footPos, exitPos, d));
                }
            }
        }

        candidates.sort(Comparator.comparingDouble(c -> c.distSq));

        // Require a REAL walkable path to the entry tile (never accept a path that stops outside a wall!).
        int tested = 0;
        for (Candidate c : candidates) {
            if (++tested > 6) break;
            BlockPos entry = up ? c.foot : c.exit;
            Path path = npc.getNavigation().createPath(entry, 0);
            if (path != null && (path.canReach() || (path.getEndNode() != null
                    && path.getEndNode().asBlockPos().distSqr(entry) <= 1.0))) {
                return new LadderClimb(npc, c.bottom, c.top, c.facing, up, c.foot, c.exit);
            }
        }
        return null;
    }

    private record Candidate(BlockPos bottom, BlockPos top, Direction facing, BlockPos foot, BlockPos exit, double distSq) {}

    private static boolean isShaftPassable(ServerLevel level, BlockPos low, BlockPos high) {
        for (int y = low.getY(); y <= high.getY() + 1; y++) {
            BlockPos p = new BlockPos(low.getX(), y, low.getZ());
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof LadderBlock || s.getBlock() instanceof TrapDoorBlock) continue;
            if (!s.getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }

    private static @Nullable BlockPos findStandableNear(ServerLevel level, BlockPos base, Direction facing) {
        Direction[] order = {facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
        for (Direction dir : order) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos p = base.relative(dir).above(dy);
                if (standable(level, p)) return p;
            }
        }
        return standable(level, base) ? base : null;
    }

    /**
     * A free, standable tile next to the top of the ladder (where you step on or off the upper floor).
     * Prefers open floor tiles that are NOT blocked by an adjacent bed (e.g. alehouse loft).
     */
    private static @Nullable BlockPos findExit(ServerLevel level, BlockPos top, Direction facing) {
        Direction[] order = {facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
        BlockPos fallback = null;
        for (Direction dir : order) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos p = top.relative(dir).above(dy);
                if (!standable(level, p)) continue;
                boolean nextToBed = false;
                for (Direction d2 : Direction.Plane.HORIZONTAL) {
                    if (level.getBlockState(p.relative(d2)).getBlock() instanceof BedBlock) {
                        nextToBed = true;
                        break;
                    }
                }
                if (!nextToBed) return p;
                if (fallback == null) fallback = p;
            }
        }
        return fallback;
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        BlockState here = level.getBlockState(p);
        BlockState above = level.getBlockState(p.above());
        BlockState below = level.getBlockState(p.below());
        boolean hereClear = here.getBlock() instanceof LadderBlock
                || here.getBlock() instanceof TrapDoorBlock
                || here.getCollisionShape(level, p).isEmpty();
        boolean aboveClear = above.getBlock() instanceof LadderBlock
                || above.getBlock() instanceof TrapDoorBlock
                || above.getCollisionShape(level, p.above()).isEmpty();
        boolean solidFloor = !below.getCollisionShape(level, p.below()).isEmpty()
                || below.getBlock() instanceof LadderBlock;
        return hereClear && aboveClear && solidFloor;
    }

    /** Opens any closed trapdoor directly in the ladder shaft (e.g. attic hatch). */
    private void openTrapdoorsIfNeeded(ServerLevel level) {
        BlockPos npcPos = npc.blockPosition();
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos p = new BlockPos(bottom.getX(), npcPos.getY() + dy, bottom.getZ());
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof TrapDoorBlock && !s.getValue(TrapDoorBlock.OPEN)) {
                level.setBlock(p, s.setValue(TrapDoorBlock.OPEN, true), 3);
            }
        }
    }

    public void tick() {
        if (state == State.DONE || state == State.FAILED) {
            npc.setClimbingForGoal(false);
            return;
        }
        if (!(npc.level() instanceof ServerLevel level)) {
            fail();
            return;
        }
        if (++ticks > MAX_TICKS) {
            fail();
            return;
        }

        npc.setClimbingForGoal(true);
        double cx = bottom.getX() + 0.5;
        double cz = bottom.getZ() + 0.5;

        double movedSq = (npc.getX() - lastX) * (npc.getX() - lastX)
                + (npc.getY() - lastY) * (npc.getY() - lastY)
                + (npc.getZ() - lastZ) * (npc.getZ() - lastZ);
        lastX = npc.getX();
        lastY = npc.getY();
        lastZ = npc.getZ();

        if (up) {
            tickUp(level, cx, cz, movedSq);
        } else {
            tickDown(level, cx, cz, movedSq);
        }
    }

    private void tickUp(ServerLevel level, double cx, double cz, double movedSq) {
        switch (state) {
            case APPROACH -> {
                double dist = horizontal(foot);
                double ladderDist = horizontal(bottom);
                // NEVER start climbing through a solid wall! Only transition when actually touching
                // the ladder OR standing close on the open `foot` side of the ladder.
                boolean atLadder = npc.onClimbable()
                        || (ladderDist < ARRIVE_DIST && Math.abs(npc.getY() - bottom.getY()) < 1.35 && isOpenLineToLadder(level))
                        || (dist < 0.75 && Math.abs(npc.getY() - foot.getY()) < 1.25);
                if (atLadder) {
                    npc.getNavigation().stop();
                    stuckTicks = 0;
                    bestProgress = npc.getY();
                    state = State.CLIMB;
                    return;
                }
                if (npc.getNavigation().isDone()) {
                    npc.getNavigation().moveTo(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, 1.2);
                }
                if (movedSq < 0.002 && dist > 0.6) {
                    if (++stuckTicks > STUCK_APPROACH_TICKS) fail();
                } else {
                    stuckTicks = 0;
                }
            }
            case CLIMB -> {
                openTrapdoorsIfNeeded(level);
                npc.getNavigation().stop();
                // Face INTO the wall behind the ladder for natural animation.
                Direction intoWall = facing.getOpposite();
                npc.getLookControl().setLookAt(
                        cx + intoWall.getStepX(),
                        npc.getEyeY() + 0.6,
                        cz + intoWall.getStepZ()
                );

                // Smooth direct steering straight into and up the shaft centerline (never stall on foot tile!).
                double dx = cx - npc.getX();
                double dz = cz - npc.getZ();
                double hDist = Math.sqrt(dx * dx + dz * dz);
                double steer = hDist > 0.06 ? 0.18 : 0.0;
                double vx = hDist > 0.06 ? (dx / hDist) * steer : 0.0;
                double vz = hDist > 0.06 ? (dz / hDist) * steer : 0.0;
                double vy = npc.onClimbable() ? 0.20 : (hDist < 0.75 ? 0.14 : npc.getDeltaMovement().y);
                npc.setDeltaMovement(vx, vy, vz);

                // Climb high enough to clear the upper floor lip cleanly without slamming the ceiling.
                double exitY = Math.max(top.getY() + 0.45, topExit.getY() - 0.15);
                if (npc.getY() >= exitY) {
                    exitTicks = 0;
                    stuckTicks = 0;
                    state = State.EXIT;
                    return;
                }

                if (npc.getY() > bestProgress + 0.08) {
                    bestProgress = npc.getY();
                    stuckTicks = 0;
                } else if (++stuckTicks > STUCK_CLIMB_TICKS) {
                    fail();
                }
            }
            case EXIT -> {
                openTrapdoorsIfNeeded(level);
                exitTicks++;
                double ex = topExit.getX() + 0.5;
                double ez = topExit.getZ() + 0.5;
                double dx = ex - npc.getX();
                double dz = ez - npc.getZ();
                double len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));

                // Drive firmly sideways onto the loft floor tile so the NPC never slips back down the shaft.
                if (len > 0.12) {
                    Vec3 v = npc.getDeltaMovement();
                    double pushY = (npc.getY() < topExit.getY() + 0.12) ? Math.max(v.y, 0.22) : Math.max(v.y, 0.0);
                    npc.setDeltaMovement((dx / len) * 0.20, pushY, (dz / len) * 0.20);
                } else {
                    npc.getMoveControl().setWantedPosition(ex, topExit.getY(), ez, 1.0);
                }

                // Wait until actually OFF the ladder and standing cleanly on the loft floor (never fall back down!).
                boolean clearOfLadder = !npc.onClimbable() && Math.abs(npc.getY() - topExit.getY()) < 1.1;
                if (clearOfLadder && (horizontal(topExit) < 0.65 || (npc.onGround() && exitTicks > 8))) {
                    succeed();
                } else if (exitTicks > EXIT_TIMEOUT_TICKS) {
                    if (npc.getY() >= top.getY() - 0.1 && npc.onGround()) succeed();
                    else fail();
                }
            }
            default -> { }
        }
    }

    private void tickDown(ServerLevel level, double cx, double cz, double movedSq) {
        switch (state) {
            case APPROACH -> {
                double dist = horizontal(topExit);
                if (dist < ARRIVE_DIST && Math.abs(npc.getY() - topExit.getY()) < 1.6) {
                    npc.getNavigation().stop();
                    stuckTicks = 0;
                    bestProgress = npc.getY();
                    state = State.CLIMB;
                    return;
                }
                if (ticks % 20 == 1 || npc.getNavigation().isDone()) {
                    npc.getNavigation().moveTo(topExit.getX() + 0.5, topExit.getY(), topExit.getZ() + 0.5, 1.0);
                }
                if (movedSq < 0.002 && dist > 0.6) {
                    if (++stuckTicks > STUCK_APPROACH_TICKS) fail();
                } else {
                    stuckTicks = 0;
                }
            }
            case CLIMB -> {
                openTrapdoorsIfNeeded(level);
                npc.getNavigation().stop();
                Direction intoWall = facing.getOpposite();
                npc.getLookControl().setLookAt(
                        cx + intoWall.getStepX(),
                        npc.getEyeY() - 0.5,
                        cz + intoWall.getStepZ()
                );

                double dx = cx - npc.getX();
                double dz = cz - npc.getZ();
                double hDist = Math.sqrt(dx * dx + dz * dz);
                double steer = hDist > 0.05 ? 0.12 : 0.0;
                double vx = hDist > 0.05 ? (dx / hDist) * steer : 0.0;
                double vz = hDist > 0.05 ? (dz / hDist) * steer : 0.0;

                if (npc.onClimbable()) {
                    npc.setDeltaMovement(vx, -0.15, vz);
                } else {
                    npc.getMoveControl().setWantedPosition(cx, bottom.getY(), cz, 0.8);
                }

                if (npc.getY() <= bottom.getY() + 0.45 && npc.onGround()) {
                    exitTicks = 0;
                    stuckTicks = 0;
                    state = State.EXIT;
                    return;
                }

                if (npc.getY() < bestProgress - 0.08) {
                    bestProgress = npc.getY();
                    stuckTicks = 0;
                } else if (++stuckTicks > STUCK_CLIMB_TICKS + 15) {
                    fail();
                }
            }
            case EXIT -> {
                exitTicks++;
                npc.getMoveControl().setWantedPosition(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, 0.9);
                if (horizontal(foot) < 0.75 || exitTicks > EXIT_TIMEOUT_TICKS) {
                    succeed();
                }
            }
            default -> { }
        }
    }

    private void succeed() {
        npc.setClimbingForGoal(false);
        state = State.DONE;
    }

    private void fail() {
        npc.setClimbingForGoal(false);
        npc.getNavigation().stop();
        state = State.FAILED;
    }

    /** True when the block at the NPC's feet/body doesn't have a solid wall between it and the ladder. */
    private boolean isOpenLineToLadder(ServerLevel level) {
        BlockPos np = npc.blockPosition();
        // If on the same X or Z as the ladder, check directly; otherwise ensure it's on the open side.
        BlockPos mid = new BlockPos(
                (np.getX() + bottom.getX()) / 2,
                bottom.getY(),
                (np.getZ() + bottom.getZ()) / 2
        );
        BlockState ms = level.getBlockState(mid);
        if (ms.getBlock() instanceof LadderBlock || ms.getBlock() instanceof TrapDoorBlock) return true;
        return ms.getCollisionShape(level, mid).isEmpty();
    }

    private double horizontal(BlockPos p) {
        double dx = npc.getX() - (p.getX() + 0.5);
        double dz = npc.getZ() - (p.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }
}
