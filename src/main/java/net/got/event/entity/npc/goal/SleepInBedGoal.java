package net.got.event.entity.npc.goal;

import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * At night:
 * <ul>
 *   <li><b>Regular NPCs</b>: sleep in their own home where they spawned! Always strongly prefers
 *       same-floor beds inside the home (never climbs a ladder if a same-floor bed exists!),
 *       expands only if no home bed is available, and triggers sleep reliably whether standing
 *       by the head or foot of the bed.</li>
 *   <li><b>Beggars</b>: never claim house beds — they walk to a spot beside the street/road
 *       and sleep on the ground until morning.</li>
 * </ul>
 */
public final class SleepInBedGoal extends Goal {

    private static final int OWN_BUILDING_RADIUS = 7;
    private static final int HOME_SEARCH_RADIUS = 12;
    private static final int FALLBACK_SEARCH_RADIUS = 22;
    private static final int FIELD_WORKER_SEARCH_RADIUS = 36;
    private static final int SEARCH_HEIGHT = 6;
    private static final int GIVE_UP_AFTER_TICKS = 900;
    private static final int STUCK_REPATH_TICKS = 45;
    private static final int STUCK_ABORT_TICKS = 110;
    private static final long BED_BLACKLIST_TICKS = 240L;
    private static final long LADDER_BLACKLIST_TICKS = 60L;
    private static final double BED_SPEED = 1.3;

    private final SmallfolkEntity npc;
    private @Nullable BlockPos bed;
    private @Nullable BlockPos standTarget;
    private @Nullable BlockPos streetSpot;
    private boolean beggarMode;
    private int walkTicks;
    private int stuckTicks;
    private double lastX, lastY, lastZ;
    private @Nullable LadderClimb climb;
    private boolean failed;
    private long nextSearchTick;

    private final Map<Long, Long> badBeds = new HashMap<>();
    private final Map<Long, Long> badLadders = new HashMap<>();

    public SleepInBedGoal(SmallfolkEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level)) return false;
        if (npc.isTalking() || npc.isSleeping()) return false;
        if (!SmallfolkEntity.isNight(level)) return false;

        long now = level.getGameTime();
        if (now < nextSearchTick) return false;

        failed = false;
        climb = null;
        bed = null;
        standTarget = null;
        streetSpot = null;

        if (npc.isBeggar()) {
            beggarMode = true;
            streetSpot = findStreetSideSpot(level);
            if (streetSpot == null) nextSearchTick = now + 80;
            return streetSpot != null;
        }

        beggarMode = false;
        if (npc.getHome() == null) return false;

        pruneExpired(badBeds, now);
        pruneExpired(badLadders, now);

        bed = chooseBed(level, now);
        if (bed == null) {
            nextSearchTick = now + (npc.getOccupation() == NpcOccupation.FARMHAND ? 20 : 40 + npc.getRandom().nextInt(40));
        }
        return bed != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(npc.level() instanceof ServerLevel level)) return false;
        if (!SmallfolkEntity.isNight(level) || npc.isTalking() || npc.hurtTime > 0) return false;
        if (npc.isSleeping()) return true;
        if (failed || walkTicks > GIVE_UP_AFTER_TICKS) return false;
        if (beggarMode) return streetSpot != null;
        return bed != null && isFreeBed(level.getBlockState(bed));
    }

    @Override
    public void start() {
        walkTicks = 0;
        stuckTicks = 0;
        lastX = npc.getX();
        lastY = npc.getY();
        lastZ = npc.getZ();
        if (beggarMode) {
            if (streetSpot != null) {
                npc.getNavigation().moveTo(streetSpot.getX() + 0.5, streetSpot.getY(), streetSpot.getZ() + 0.5, 0.9);
            }
        } else if (climb == null) {
            walkToBed();
        }
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel level)) return;
        if (npc.isSleeping()) {
            npc.getNavigation().stop();
            return;
        }

        walkTicks++;
        long now = level.getGameTime();

        // ── Beggar: sleep on the street beside the road ───────────────────────
        if (beggarMode) {
            if (streetSpot == null) { failed = true; return; }
            double dSq = npc.distanceToSqr(streetSpot.getX() + 0.5, streetSpot.getY(), streetSpot.getZ() + 0.5);
            if (dSq <= 2.25 || (npc.getNavigation().isDone() && dSq <= 4.0)) {
                npc.getNavigation().stop();
                npc.startStreetSleep(npc.blockPosition());
                return;
            }
            if (npc.getNavigation().isDone() || walkTicks % 40 == 0) {
                npc.getNavigation().moveTo(streetSpot.getX() + 0.5, streetSpot.getY(), streetSpot.getZ() + 0.5, 0.9);
            }
            return;
        }

        // ── Regular NPC: climb ladder only if bed is on another floor ─────────
        if (bed == null) { failed = true; return; }

        if (climb != null) {
            climb.tick();
            if (climb.state() == LadderClimb.State.DONE) {
                climb = null;
                stuckTicks = 0;
                // If the bed is right beside the ladder exit (e.g. alehouse loft), sleep immediately!
                if (Math.abs(npc.getY() - bed.getY()) <= 1.6
                        && npc.distanceToSqr(bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5) <= 6.25) {
                    npc.getNavigation().stop();
                    npc.startSleeping(bed);
                    if (npc.isSleeping()) return;
                }
                standTarget = findStandableNextToBed(level, bed);
                walkToBed();
            } else if (climb.state() == LadderClimb.State.FAILED) {
                BlockPos b = climb.bottom();
                badLadders.put(BlockPos.asLong(b.getX(), 0, b.getZ()), now + LADDER_BLACKLIST_TICKS);
                failed = true;
                nextSearchTick = now + 40;
            }
            return;
        }

        // Trigger sleep reliably whether standing near the HEAD, FOOT, or standTarget tile!
        double headDistSq = npc.distanceToSqr(bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5);
        double standDistSq = standTarget != null
                ? npc.distanceToSqr(standTarget.getX() + 0.5, standTarget.getY() + 0.5, standTarget.getZ() + 0.5)
                : Double.MAX_VALUE;
        boolean sameLevel = Math.abs(npc.getY() - bed.getY()) <= 1.6;
        boolean closeEnough = headDistSq <= 4.84
                || standDistSq <= 2.25
                || (npc.getNavigation().isDone() && headDistSq <= 7.84);

        if (sameLevel && closeEnough) {
            npc.getNavigation().stop();
            npc.startSleeping(bed);
            if (!npc.isSleeping()) {
                badBeds.put(bed.asLong(), now + BED_BLACKLIST_TICKS);
                failed = true;
                nextSearchTick = now + 30;
            }
            return;
        }

        // Track actual movement so we notice obstacles/stuck corners fast.
        double movedSq = (npc.getX() - lastX) * (npc.getX() - lastX)
                + (npc.getY() - lastY) * (npc.getY() - lastY)
                + (npc.getZ() - lastZ) * (npc.getZ() - lastZ);
        lastX = npc.getX();
        lastY = npc.getY();
        lastZ = npc.getZ();

        if (movedSq < 0.0025) {
            stuckTicks++;
            if (stuckTicks == STUCK_REPATH_TICKS) {
                standTarget = findStandableNextToBed(level, bed);
                walkToBed();
            } else if (stuckTicks >= STUCK_ABORT_TICKS) {
                badBeds.put(bed.asLong(), now + BED_BLACKLIST_TICKS);
                failed = true;
                nextSearchTick = now + 40;
            }
        } else {
            stuckTicks = 0;
        }

        if (npc.getNavigation().isDone()) {
            walkToBed();
        }
    }

    @Override
    public void stop() {
        if (climb != null) {
            climb.cancel();
            climb = null;
        }
        if (npc.isSleeping()) npc.stopSleeping();
        npc.getNavigation().stop();
        bed = null;
        standTarget = null;
        streetSpot = null;
    }

    private void walkToBed() {
        BlockPos target = standTarget != null ? standTarget : bed;
        if (target != null) {
            npc.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, BED_SPEED);
        }
    }

    private static boolean isFreeBed(BlockState state) {
        return state.getBlock() instanceof BedBlock
                && state.getValue(BedBlock.PART) == BedPart.HEAD
                && !state.getValue(BedBlock.OCCUPIED);
    }

    private static BlockPos findStandableNextToBed(ServerLevel level, BlockPos headPos) {
        BlockState state = level.getBlockState(headPos);
        if (!(state.getBlock() instanceof BedBlock)) return headPos;
        Direction facing = state.getValue(BedBlock.FACING);
        BlockPos footPos = headPos.relative(facing.getOpposite());

        // Prefer tiles next to the HEAD first so NPCs walk right beside the pillow.
        BlockPos[] around = {
                headPos.relative(facing.getClockWise()),
                headPos.relative(facing.getCounterClockWise()),
                headPos.relative(facing),
                footPos.relative(facing.getClockWise()),
                footPos.relative(facing.getCounterClockWise()),
                footPos.relative(facing.getOpposite())
        };
        for (BlockPos p : around) {
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
                return p;
            }
        }
        return headPos;
    }

    /**
     * Three-phase bed selection:
     * 1) Tight search inside the NPC's OWN building (radius 6): same floor -> stairs -> ladder.
     *    Prevents the butcher &amp; alehouse workers from leaving for a neighbor house's ground-floor bed!
     * 2) Nearby search (radius 12) only if their own building has no free reachable bed.
     * 3) Wider village fallback (radius 22).
     */
    private @Nullable BlockPos chooseBed(ServerLevel level, long now) {
        BlockPos home = npc.getHome();
        if (home == null) return null;

        long assigned = npc.getPersistentData().getLongOr("got_bed", Long.MIN_VALUE);
        if (assigned != Long.MIN_VALUE) {
            BlockPos mine = pickBestBedInRadius(level, BlockPos.of(assigned), 0);
            if (mine != null) return mine;
        }

        BlockPos own = pickBestBedInRadius(level, home, OWN_BUILDING_RADIUS);
        if (own != null) return own;

        BlockPos near = pickBestBedInRadius(level, home, HOME_SEARCH_RADIUS);
        if (near != null) return near;

        BlockPos fallback = pickBestBedInRadius(level, home, FALLBACK_SEARCH_RADIUS);
        if (fallback != null) return fallback;

        // Outdoor field farmhands spawn away from the barn: allow a wider search so they head in to sleep.
        if (npc.getOccupation() == NpcOccupation.FARMHAND) {
            return pickBestBedInRadius(level, home, FIELD_WORKER_SEARCH_RADIUS);
        }
        return null;
    }

    private @Nullable BlockPos pickBestBedInRadius(ServerLevel level, BlockPos home, int radius) {
        List<BlockPos> sameFloor = new ArrayList<>();
        List<BlockPos> otherFloor = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int x = home.getX() + dx;
                int z = home.getZ() + dz;
                if (!level.hasChunkAt(pos.set(x, home.getY(), z))) continue;
                for (int dy = -SEARCH_HEIGHT; dy <= SEARCH_HEIGHT; dy++) {
                    pos.set(x, home.getY() + dy, z);
                    if (!isFreeBed(level.getBlockState(pos)) || badBeds.containsKey(pos.asLong())) continue;
                    BlockPos imm = pos.immutable();
                    if (Math.abs(imm.getY() - npc.getBlockY()) < 2) {
                        sameFloor.add(imm);
                    } else {
                        otherFloor.add(imm);
                    }
                }
            }
        }

        // Prefer beds closest to the home center / NPC on the SAME floor first!
        Comparator<BlockPos> byDist = Comparator.comparingDouble(
                b -> npc.distanceToSqr(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5));
        sameFloor.sort(byDist);
        otherFloor.sort(byDist);

        // Pass 1: Same floor (NO ladder needed — fixes smith climbing ladder with bed right there!).
        int tested = 0;
        for (BlockPos candidate : sameFloor) {
            if (++tested > 10) break;
            BlockPos stand = findStandableNextToBed(level, candidate);
            Path path = npc.getNavigation().createPath(stand, 1);
            if (path != null && (path.canReach() || (path.getEndNode() != null
                    && path.getEndNode().asBlockPos().distSqr(stand) <= 9.0))) {
                climb = null;
                standTarget = stand;
                return candidate;
            }
            // Also try pathing directly to the bed block itself if stand tile was tight (e.g. smithy trapdoors).
            Path bedPath = npc.getNavigation().createPath(candidate, 1);
            if (bedPath != null && (bedPath.canReach() || (bedPath.getEndNode() != null
                    && bedPath.getEndNode().asBlockPos().distSqr(candidate) <= 9.0))) {
                climb = null;
                standTarget = candidate;
                return candidate;
            }
            // If NPC is already right in the same room near the bed, take it directly.
            if (npc.distanceToSqr(candidate.getX() + 0.5, candidate.getY() + 0.5, candidate.getZ() + 0.5) <= 9.0) {
                climb = null;
                standTarget = stand;
                return candidate;
            }
        }

        // Pass 2: Other floor — try NORMAL STAIRS PATHING FIRST (fixes butcher & any stair house!),
        // then fall back to a reachable ladder.
        tested = 0;
        for (BlockPos candidate : otherFloor) {
            if (++tested > 8) break;
            BlockPos stand = findStandableNextToBed(level, candidate);
            Path stairPath = npc.getNavigation().createPath(stand, 1);
            if (stairPath != null && (stairPath.canReach() || (stairPath.getEndNode() != null
                    && stairPath.getEndNode().asBlockPos().distSqr(stand) <= 6.25))) {
                climb = null;
                standTarget = stand;
                return candidate;
            }
        }

        // Pass 3: Other floor via reachable ladder (farmstead, alehouse, etc.).
        Set<Long> blockedLadders = new HashSet<>(badLadders.keySet());
        tested = 0;
        for (BlockPos candidate : otherFloor) {
            if (++tested > 6) break;
            int dy = candidate.getY() - npc.getBlockY();
            LadderClimb route = LadderClimb.find(npc, level, candidate, candidate.getY(), dy > 0, blockedLadders);
            if (route != null) {
                climb = route;
                standTarget = findStandableNextToBed(level, candidate);
                return candidate;
            }
        }
        return null;
    }

    /** Picks a flat outdoor spot beside a road/path (gravel, dirt path, cobble) for beggars to sleep. */
    private @Nullable BlockPos findStreetSideSpot(ServerLevel level) {
        BlockPos origin = npc.blockPosition();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (!level.hasChunkAt(p.set(x, origin.getY(), z))) continue;
                for (int dy = -2; dy <= 2; dy++) {
                    p.set(x, origin.getY() + dy, z);
                    BlockState ground = level.getBlockState(p.below());
                    if (ground.getCollisionShape(level, p.below()).isEmpty()) continue;
                    if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
                    if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
                    if (!level.canSeeSky(p)) continue;

                    boolean isRoad = ground.is(Blocks.GRAVEL) || ground.is(Blocks.DIRT_PATH)
                            || ground.is(Blocks.COBBLESTONE) || ground.is(Blocks.COARSE_DIRT);
                    boolean nextToRoad = false;
                    if (!isRoad) {
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            BlockState adj = level.getBlockState(p.below().relative(d));
                            if (adj.is(Blocks.GRAVEL) || adj.is(Blocks.DIRT_PATH) || adj.is(Blocks.COBBLESTONE)) {
                                nextToRoad = true;
                                break;
                            }
                        }
                    }

                    double dist = dx * dx + dz * dz;
                    // Strongly prefer right beside the road over directly in the middle or far off.
                    double penalty = nextToRoad ? -100.0 : (isRoad ? -40.0 : 0.0);
                    double score = dist + penalty;
                    if (score < bestScore) {
                        bestScore = score;
                        best = p.immutable();
                    }
                }
            }
        }
        return best != null ? best : origin;
    }

    private static void pruneExpired(Map<Long, Long> map, long now) {
        map.entrySet().removeIf(e -> now >= e.getValue());
    }
}
