package net.got.worldgen.biome.placers;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * Shape of a broadleaf tree, in the spirit of vanilla's "fancy" (big oak) trees but with the details of
 * the hand-built reference trees (broadleaf_tree1 / broadleaf_tree2):
 *
 * <ul>
 *   <li>a detailed base: plus-shaped root flare tapering into a thick trunk,</li>
 *   <li>a handful of straight diagonal branches running from the trunk to lumpy, bottom-heavy leaf clusters;
 *       the inner part of each branch is solid wood, the outer part thin branch blocks, with a few
 *       thin twigs reaching into the leaves,</li>
 *   <li>a leaf cluster on top of the trunk, and dense rounded clusters at every branch end.</li>
 * </ul>
 *
 * All coordinates are offsets from the start position (first free block above the ground, centre of
 * the trunk). The class has no Minecraft dependencies so it can be tested on its own.
 */
final class BroadleafTreeGenerator {

    /** Minimal random source (adapted from Minecraft's RandomSource by the trunk placer). */
    interface Rand {
        int nextInt(int bound);

        double nextDouble();

        boolean nextBoolean();
    }

    record Cell(int x, int y, int z) {
    }

    /** A leaf cluster: centre plus radius. */
    record Puff(int x, int y, int z, int radius) {
    }

    static final class Result {
        /** Solid full-bark wood (trunk, roots, inner part of the branches). */
        final Set<Cell> wood = new LinkedHashSet<>();
        /** Thin wall-style branch blocks. */
        final Set<Cell> thin = new LinkedHashSet<>();
        final List<Puff> puffs = new ArrayList<>();
    }

    private static final int[][] CARDINALS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private final Rand rnd;
    private final Result out = new Result();
    private final int totalHeight;
    private final int trunkHeight;
    private final int clusterRadius;
    /** No branch tip or twig may end further than this (horizontally) from the trunk. */
    private final double maxStray;

    private int kinkY = -1;
    private int kinkX;
    private int kinkZ;

    private BroadleafTreeGenerator(Rand rnd, int freeTreeHeight) {
        this.rnd = rnd;
        // squat trees: the crown starts lower and the whole tree tops out several blocks shorter
        this.totalHeight = freeTreeHeight + 2 + rnd.nextInt(2);
        this.trunkHeight = Math.round(totalHeight * 0.5F);
        this.clusterRadius = totalHeight >= 14 ? 3 : 2;
        this.maxStray = clusterRadius + 1.5;
    }

    static Result generate(Rand rnd, int freeTreeHeight) {
        BroadleafTreeGenerator g = new BroadleafTreeGenerator(rnd, freeTreeHeight);
        g.buildTrunk();
        g.buildBranches();
        return g.out;
    }

    // ---------------------------------------------------------------------------------------
    // trunk

    private int columnX(int y) {
        return kinkY >= 0 && y >= kinkY ? kinkX : 0;
    }

    private int columnZ(int y) {
        return kinkY >= 0 && y >= kinkY ? kinkZ : 0;
    }

    private void buildTrunk() {
        // root flare: a plus whose arms taper off over one to three layers
        for (int[] d : CARDINALS) {
            if (rnd.nextInt(100) >= 85) continue;
            wood(d[0], 0, d[1]);
            if (rnd.nextInt(100) < 75) {
                if (rnd.nextInt(100) < 60) wood(d[0], 1, d[1]);
                else thin(d[0], 1, d[1]);
                if (rnd.nextInt(100) < 35) thin(d[0], 2, d[1]);
            }
        }
        if (rnd.nextInt(100) < 35) {
            int i = rnd.nextInt(4);
            int[] a = CARDINALS[i];
            int[] b = CARDINALS[(i + 1) & 3];
            wood(a[0] + b[0], 0, a[1] + b[1]);
        }

        // core column, with an optional one-block kink
        if (trunkHeight >= 7 && rnd.nextInt(100) < 30) {
            int[] kink = CARDINALS[rnd.nextInt(4)];
            kinkY = 3 + rnd.nextInt(trunkHeight - 5);
            kinkX = kink[0];
            kinkZ = kink[1];
        }
        for (int y = 0; y <= trunkHeight; y++) {
            if (y == kinkY) wood(0, y, 0);
            wood(columnX(y), y, columnZ(y));
        }
    }

    // ---------------------------------------------------------------------------------------
    // branches and crown

    private void buildBranches() {
        int count = 4 + rnd.nextInt(3);
        double reach = Math.max(2.5, totalHeight * 0.17);
        double yLow = totalHeight * 0.4;
        double yHigh = totalHeight * 0.78;
        double angle0 = rnd.nextDouble() * Math.PI * 2;

        for (int i = 0; i < count; i++) {
            // spread the branches evenly around the trunk and up through the crown
            double t = (i + rnd.nextDouble() * 0.6) / count;
            double angle = angle0 + i * 2.399963 + (rnd.nextDouble() - 0.5) * 0.5; // golden angle
            int endY = (int) Math.round(yLow + (yHigh - yLow) * ((i * 3 + 1) % count) / Math.max(1, count - 1));
            // longest branches in the middle of the crown, shorter towards top and bottom
            double mid = (endY - yLow) / (yHigh - yLow);
            double dist = reach * (0.7 + 0.45 * Math.sin(Math.PI * Math.min(1.0, Math.max(0.0, mid))))
                    * (0.9 + rnd.nextDouble() * 0.2);
            dist = Math.min(dist, maxStray - 0.9); // no long reaching branches
            int ex = (int) Math.round(Math.cos(angle) * dist);
            int ez = (int) Math.round(Math.sin(angle) * dist);
            int horizontal = Math.max(Math.abs(ex), Math.abs(ez));
            if (horizontal < 2) {
                ex = Math.round((float) Math.signum(Math.cos(angle))) * 2;
                ez = 0;
                horizontal = 2;
            }
            // rise at most one block per block of horizontal run (45 degrees), never a vertical post
            double slope = 0.35 + rnd.nextDouble() * 0.25;
            if (Math.hypot(ex, ez) > maxStray - 0.3) continue; // too far out: drop this branch
            int rise = Math.max(1, (int) Math.round(horizontal * slope * 1.6));
            int startY = Math.min(Math.max(3, endY - rise), trunkHeight - 1);
            endY = Math.min(endY, startY + horizontal);
            int sx = columnX(startY);
            int sz = columnZ(startY);
            branch(sx, startY, sz, sx + ex, endY, sz + ez);
        }

        // crown on top of the trunk
        int topX = columnX(trunkHeight);
        int topZ = columnZ(trunkHeight);
        int twig = 1 + rnd.nextInt(2);
        for (int h = 1; h <= twig; h++) thin(topX, trunkHeight + h, topZ);
        out.puffs.add(new Puff(topX, trunkHeight + twig + 1, topZ, clusterRadius + 1));
    }

    /** A straight branch: solid wood next to the trunk, thin branch blocks further out, twigs in the leaves. */
    private void branch(int sx, int sy, int sz, int ex, int ey, int ez) {
        List<int[]> line = line(sx, sy, sz, ex, ey, ez);
        int woodCells = (int) Math.round(line.size() * (0.45 + rnd.nextDouble() * 0.2));
        woodCells = Math.max(1, Math.min(woodCells, line.size() - 1));
        for (int i = 0; i < woodCells; i++) {
            int[] p = line.get(i);
            wood(p[0], p[1], p[2]);
        }
        // the thin outer part climbs as a staircase of face-connected blocks, never as a vertical post
        int[] last = line.get(woodCells - 1);
        int[] end = line.get(line.size() - 1);
        // climb at most one block per horizontal step
        int run = Math.abs(end[0] - last[0]) + Math.abs(end[2] - last[2]);
        end = new int[]{end[0], last[1] + Math.min(end[1] - last[1], run), end[2]};
        int[] tip = stairs(last, end);

        // twigs reaching outwards and upwards into the leaf cluster (never a straight vertical post)
        boolean alongX = Math.abs(ex - sx) >= Math.abs(ez - sz);
        int outX = alongX ? Integer.signum(ex - sx) : 0;
        int outZ = alongX ? 0 : Integer.signum(ez - sz);
        int twigs = 1 + rnd.nextInt(2);
        int[] newTip = tip;
        for (int k = 0; k < twigs; k++) {
            int x = tip[0];
            int y = tip[1];
            int z = tip[2];
            int stepX = outX;
            int stepZ = outZ;
            if (k == 1 || rnd.nextInt(3) == 0) {
                // sideways twig, on whichever side is clear
                int side = rnd.nextBoolean() ? 1 : -1;
                stepX = alongX ? 0 : side;
                stepZ = alongX ? side : 0;
                if (!twigFits(x + stepX, y, z + stepZ)) {
                    stepX = -stepX;
                    stepZ = -stepZ;
                }
            }
            if (!twigFits(x + stepX, y, z + stepZ) || strays(sx, sz, x + stepX, z + stepZ)) continue;
            int length = 1 + rnd.nextInt(2);
            for (int q = 0; q < length; q++) {
                if (q > 0 && (!twigFits(x + stepX, y, z + stepZ) || strays(sx, sz, x + stepX, z + stepZ))) break;
                x += stepX;
                z += stepZ;
                thin(x, y, z);
                y++;
                thin(x, y, z);
            }
            if (k == 0) newTip = new int[]{x, y, z};
        }
        tip = newTip;

        out.puffs.add(new Puff(tip[0], tip[1] + 1, tip[2], clusterRadius));
    }

    /** True when (x, z) is further from the branch's start column than a branch may reach. */
    private boolean strays(int sx, int sz, int x, int z) {
        return Math.hypot(x - sx, z - sz) > maxStray;
    }

    /** A twig step at (x, y) is fine when it is empty and would not stack onto another thin block. */
    private boolean twigFits(int x, int y, int z) {
        Cell c = new Cell(x, y, z);
        if (out.wood.contains(c) || out.thin.contains(c)) return false;
        return !out.thin.contains(new Cell(x, y - 1, z)) && !out.thin.contains(new Cell(x, y + 1, z))
                && !out.thin.contains(new Cell(x, y + 2, z));
    }

    /**
     * Places thin blocks from just after {@code from} up to {@code to}: one horizontal step at a time, with
     * a block climbed in between wherever the slope calls for it. Returns the last cell.
     */
    private int[] stairs(int[] from, int[] to) {
        int x = from[0];
        int y = from[1];
        int z = from[2];
        int dy = to[1] - y;
        int steps = Math.abs(to[0] - x) + Math.abs(to[2] - z);
        int risen = 0;
        for (int k = 1; k <= steps; k++) {
            int remX = to[0] - x;
            int remZ = to[2] - z;
            if (Math.abs(remX) >= Math.abs(remZ)) x += Integer.signum(remX);
            else z += Integer.signum(remZ);
            thin(x, y, z);
            int target = (int) Math.round((double) dy * k / steps);
            while (risen < target) {
                y++;
                risen++;
                thin(x, y, z);
            }
        }
        while (risen < dy) {
            y++;
            risen++;
            thin(x, y, z);
        }
        return new int[]{x, y, z};
    }

    /** Cells from (just after) the start to the end, stepping along the longest axis. */
    private static List<int[]> line(int sx, int sy, int sz, int ex, int ey, int ez) {
        int dx = ex - sx;
        int dy = ey - sy;
        int dz = ez - sz;
        int n = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        List<int[]> cells = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            double f = (double) i / n;
            cells.add(new int[]{
                    (int) Math.round(sx + dx * f),
                    (int) Math.round(sy + dy * f),
                    (int) Math.round(sz + dz * f)});
        }
        return cells;
    }

    private void wood(int x, int y, int z) {
        Cell c = new Cell(x, y, z);
        out.thin.remove(c);
        out.wood.add(c);
    }

    private void thin(int x, int y, int z) {
        Cell c = new Cell(x, y, z);
        if (!out.wood.contains(c)) out.thin.add(c);
    }

    // ---------------------------------------------------------------------------------------
    // leaves

    /**
     * Leaf offsets (relative to the cluster centre) for one cluster of the given radius.
     *
     * <p>The cluster is a union of overlapping lobes instead of one ellipsoid, so the outline is lumpy:
     * a big core lobe sitting slightly low, a ring of 4-6 smaller lobes around it (biased downwards) and
     * one or two small caps on top. Every lobe is a rounded ellipsoid a little deeper below its centre
     * than above it, and the ring lobes sit lower than the core, so the mass is in the lower half and the
     * underside is bumpy rather than flat. Cells near a lobe's surface are only filled some of the time
     * (ragged edge), and a few leaves drip below the rim.
     */
    static List<int[]> puffCells(DoubleSupplier rnd, int radius) {
        double r = radius + 0.9;

        // lobe = {cx, cy, cz, lobeRadius}
        List<double[]> lobes = new ArrayList<>();
        lobes.add(new double[]{0, -0.08 * r, 0, r * 0.78});

        int ring = 4 + (int) (rnd.getAsDouble() * (radius >= 3 ? 3 : 2)); // 4-5, or 4-6 for big clusters
        double a0 = rnd.getAsDouble() * Math.PI * 2;
        for (int i = 0; i < ring; i++) {
            double a = a0 + i * (Math.PI * 2 / ring) + (rnd.getAsDouble() - 0.5) * 0.7;
            double dist = r * (0.3 + 0.15 * rnd.getAsDouble());
            double cy = r * (-0.32 + 0.4 * (rnd.getAsDouble() - 0.5));
            double lr = r * (0.52 + 0.13 * rnd.getAsDouble());
            lobes.add(new double[]{Math.cos(a) * dist, cy, Math.sin(a) * dist, lr});
        }
        int caps = 1 + (int) (rnd.getAsDouble() * 2);
        for (int i = 0; i < caps; i++) {
            double a = rnd.getAsDouble() * Math.PI * 2;
            double dist = r * 0.25 * rnd.getAsDouble();
            lobes.add(new double[]{Math.cos(a) * dist, r * 0.25, Math.sin(a) * dist, r * 0.6});
        }

        double rim = r * 1.1;          // outer edge of the crown, used for the drips
        int h = (int) Math.ceil(rim) + 1;
        int down = (int) Math.ceil(r * 1.5);
        int up = (int) Math.ceil(r);

        List<int[]> cells = new ArrayList<>();
        // lowest leaf of every column, to hang a few drips from the rim
        java.util.Map<Integer, int[]> lowest = new java.util.HashMap<>();

        for (int dx = -h; dx <= h; dx++) {
            for (int dz = -h; dz <= h; dz++) {
                for (int dy = -down; dy <= up; dy++) {
                    double y = dy;
                    double d2 = Double.MAX_VALUE;
                    for (double[] l : lobes) {
                        double ex = dx - l[0];
                        double ez = dz - l[2];
                        double ey = y - l[1];
                        double lv = ey > 0 ? l[3] * 0.92 : l[3] * 1.1; // flat topped, deep bottomed
                        d2 = Math.min(d2, (ex * ex + ez * ez) / (l[3] * l[3]) + (ey * ey) / (lv * lv));
                    }
                    if (d2 > 1.0) continue;
                    if (d2 >= 0.6 && rnd.getAsDouble() >= 1.0 - (d2 - 0.6) / 0.4 * 0.6) continue;
                    cells.add(new int[]{dx, dy, dz});
                    int[] low = lowest.get(dx * 64 + dz);
                    if (low == null || dy < low[1]) lowest.put(dx * 64 + dz, new int[]{dx, dy, dz});
                }
            }
        }

        // ragged fringe: a few leaves hanging under the outer part of the crown
        for (int[] low : lowest.values()) {
            double hc = Math.sqrt(low[0] * low[0] + low[2] * low[2]) / rim;
            if (hc < 0.45) continue;
            double roll = rnd.getAsDouble();
            if (roll < 0.2) {
                cells.add(new int[]{low[0], low[1] - 1, low[2]});
                if (roll < 0.05) cells.add(new int[]{low[0], low[1] - 2, low[2]});
            }
        }
        return cells;
    }
}
