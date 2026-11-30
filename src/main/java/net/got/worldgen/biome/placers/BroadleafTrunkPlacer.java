package net.got.worldgen.biome.placers;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Broadleaf trunk: a thick 2x2 trunk with staggered column tops, a flared root base,
 * and a forking crown / side stubs built from the tree's custom wood branch blocks
 * (configured through the optional "branch_provider"; falls back to logs when absent).
 */
public class BroadleafTrunkPlacer extends TrunkPlacer {

    private static final double TRUNK_HEIGHT_SCALE = 0.6D;

    private static final float EDGE_ROOT_CHANCE = 0.85F;
    private static final float TALL_ROOT_CHANCE = 0.45F;
    private static final float CORNER_ROOT_CHANCE = 0.30F;

    public static final MapCodec<BroadleafTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(instance ->
            trunkPlacerParts(instance)
                    .and(BlockStateProvider.CODEC.optionalFieldOf("branch_provider")
                            .forGetter(p -> p.branchProvider))
                    .apply(instance, BroadleafTrunkPlacer::new));

    private final Optional<BlockStateProvider> branchProvider;

    public BroadleafTrunkPlacer(int baseHeight, int heightRandA, int heightRandB) {
        this(baseHeight, heightRandA, heightRandB, Optional.empty());
    }

    public BroadleafTrunkPlacer(int baseHeight, int heightRandA, int heightRandB,
                                Optional<BlockStateProvider> branchProvider) {
        super(baseHeight, heightRandA, heightRandB);
        this.branchProvider = branchProvider;
    }

    @Override
    protected TrunkPlacerType<?> type() {
        return TreePlacers.GOT_BROADLEAF_TRUNK_PLACER.get();
    }

    @Override
    public List<FoliagePlacer.FoliageAttachment> placeTrunk(
            LevelSimulatedReader level,
            BiConsumer<BlockPos, BlockState> placer,
            RandomSource random,
            int freeTreeHeight,
            BlockPos startPos,
            TreeConfiguration config) {

        int treeHeight = freeTreeHeight + 2;
        int trunkHeight = Math.max(7, Mth.floor((double) treeHeight * TRUNK_HEIGHT_SCALE));

        Set<BlockPos> solid = new HashSet<>();
        List<FoliagePlacer.FoliageAttachment> attachments = new ArrayList<>();

        // ---- 2x2 trunk with staggered column tops -------------------------------------------
        int[][] cols = { {0, 0}, {1, 0}, {0, 1}, {1, 1} };
        int[] heights = new int[4];
        for (int i = 0; i < 4; i++) {
            heights[i] = trunkHeight - random.nextInt(3);
        }
        heights[random.nextInt(4)] = trunkHeight;

        for (int i = 0; i < 4; i++) {
            BlockPos base = startPos.offset(cols[i][0], 0, cols[i][1]);
            setDirtAt(level, placer, random, base.below(), config);
            for (int y = 0; y < heights[i]; y++) {
                BlockPos p = base.above(y);
                if (placeLog(level, placer, random, p, config)) {
                    solid.add(p.immutable());
                }
            }
        }

        // ---- root flare around the base ------------------------------------------------------
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                boolean insideX = x >= 0 && x <= 1;
                boolean insideZ = z >= 0 && z <= 1;
                if (insideX && insideZ) continue;

                boolean corner = !insideX && !insideZ;
                if (random.nextFloat() >= (corner ? CORNER_ROOT_CHANCE : EDGE_ROOT_CHANCE)) continue;

                int rootHeight = 1;
                if (!corner && random.nextFloat() < TALL_ROOT_CHANCE) rootHeight = 2;

                BlockPos base = startPos.offset(x, 0, z);
                int drop = 0;
                while (drop < 3 && isFree(level, base.below(drop + 1))) drop++;
                setDirtAt(level, placer, random, base.below(drop + 1), config);

                for (int dy = -drop; dy < rootHeight; dy++) {
                    BlockPos p = base.above(dy);
                    if (placeLog(level, placer, random, p, config)) {
                        solid.add(p.immutable());
                    }
                }
            }
        }

        // ---- branches ------------------------------------------------------------------------
        Map<BlockPos, Direction.Axis> branches = new LinkedHashMap<>();
        int topY = startPos.getY() + trunkHeight;

        // crown limbs: out sideways, rising a little, then forking upward
        int limbCount = 5 + random.nextInt(3);
        double angleOffset = random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < limbCount; i++) {
            double angle = angleOffset + (Math.PI * 2.0D * i) / limbCount + (random.nextDouble() - 0.5D) * 0.6D;
            int col = columnToward(angle);
            int originY = Math.min(topY - 1 - random.nextInt(3), startPos.getY() + heights[col] - 1);
            BlockPos origin = new BlockPos(startPos.getX() + cols[col][0], originY, startPos.getZ() + cols[col][1]);

            int length = 3 + random.nextInt(3);
            int riseEvery = 2 + random.nextInt(2);
            List<BlockPos> path = buildPath(origin, angle, length, riseEvery);
            Direction.Axis axis = dominantAxis(angle);
            for (BlockPos p : path) {
                addBranch(level, branches, solid, p, axis);
            }

            BlockPos tip = path.isEmpty() ? origin : path.get(path.size() - 1);

            // upward shoot at the end of the limb
            int shootHeight = 2 + random.nextInt(2);
            BlockPos shootTop = tip;
            for (int h = 1; h <= shootHeight; h++) {
                shootTop = tip.above(h);
                addBranch(level, branches, solid, shootTop, Direction.Axis.Y);
            }

            // optional second fork leaning off to one side
            if (random.nextFloat() < 0.6F) {
                double forkAngle = angle + (random.nextBoolean() ? 0.9D : -0.9D);
                List<BlockPos> fork = buildPath(tip.above(1), forkAngle, 2 + random.nextInt(2), 1);
                Direction.Axis forkAxis = dominantAxis(forkAngle);
                BlockPos forkTip = tip.above(1);
                for (BlockPos p : fork) {
                    addBranch(level, branches, solid, p, forkAxis);
                    forkTip = p;
                }
                attachments.add(new FoliagePlacer.FoliageAttachment(forkTip, 0, false));
            }

            attachments.add(new FoliagePlacer.FoliageAttachment(shootTop, 0, false));
        }

        // small side stubs partway up the trunk
        int stubCount = 1 + random.nextInt(3);
        for (int i = 0; i < stubCount; i++) {
            if (random.nextFloat() < 0.4F) continue;
            double angle = random.nextDouble() * Math.PI * 2.0D;
            int col = columnToward(angle);
            int y = startPos.getY() + Mth.floor(trunkHeight * (0.4D + random.nextDouble() * 0.25D));
            y = Math.min(y, startPos.getY() + heights[col] - 1);
            BlockPos origin = new BlockPos(startPos.getX() + cols[col][0], y, startPos.getZ() + cols[col][1]);
            List<BlockPos> path = buildPath(origin, angle, 1 + random.nextInt(2), 99);
            Direction.Axis axis = dominantAxis(angle);
            for (BlockPos p : path) {
                addBranch(level, branches, solid, p, axis);
            }
        }

        // trunk-top foliage so the crown is never hollow
        attachments.add(new FoliagePlacer.FoliageAttachment(startPos.above(trunkHeight), 0, false));

        placeBranches(level, placer, random, branches, solid, config);
        return attachments;
    }

    // ---------------------------------------------------------------------------------------

    private static int columnToward(double angle) {
        int cx = Math.cos(angle) >= 0.0D ? 1 : 0;
        int cz = Math.sin(angle) >= 0.0D ? 1 : 0;
        return cz * 2 + cx; // index into {0,0},{1,0},{0,1},{1,1}
    }

    private static Direction.Axis dominantAxis(double angle) {
        return Math.abs(Math.cos(angle)) >= Math.abs(Math.sin(angle)) ? Direction.Axis.X : Direction.Axis.Z;
    }

    /** Face-connected path (no diagonal steps) heading along the angle, climbing 1 block every riseEvery steps. */
    private static List<BlockPos> buildPath(BlockPos from, double angle, int length, int riseEvery) {
        List<BlockPos> path = new ArrayList<>();
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        double fx = from.getX() + 0.5D;
        double fz = from.getZ() + 0.5D;
        BlockPos cur = from;

        for (int i = 1; i <= length; i++) {
            fx += dx;
            fz += dz;
            int nx = Mth.floor(fx);
            int nz = Mth.floor(fz);

            if (nx != cur.getX() && nz != cur.getZ()) {
                cur = new BlockPos(nx, cur.getY(), cur.getZ());
                path.add(cur);
            }
            BlockPos next = new BlockPos(nx, cur.getY(), nz);
            if (!next.equals(cur)) {
                cur = next;
                path.add(cur);
            }
            if (i % riseEvery == 0) {
                cur = cur.above();
                path.add(cur);
            }
        }
        return path;
    }

    private void addBranch(LevelSimulatedReader level, Map<BlockPos, Direction.Axis> branches,
                           Set<BlockPos> solid, BlockPos pos, Direction.Axis axis) {
        if (solid.contains(pos) || branches.containsKey(pos)) return;
        if (!isFree(level, pos)) return;
        branches.put(pos.immutable(), axis);
    }

    private void placeBranches(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> placer,
                               RandomSource random, Map<BlockPos, Direction.Axis> branches,
                               Set<BlockPos> solid, TreeConfiguration config) {
        Set<BlockPos> all = new HashSet<>(solid);
        all.addAll(branches.keySet());

        for (Map.Entry<BlockPos, Direction.Axis> entry : branches.entrySet()) {
            BlockPos pos = entry.getKey();

            if (branchProvider.isPresent()) {
                BlockState state = branchProvider.get().getState(random, pos);
                placer.accept(pos, connectWall(state, pos, all));
            } else {
                Direction.Axis axis = entry.getValue();
                placeLog(level, placer, random, pos, config, s ->
                        s.hasProperty(RotatedPillarBlock.AXIS) ? s.setValue(RotatedPillarBlock.AXIS, axis) : s);
            }
        }
    }

    /** Sets wall connection / post properties from the neighbouring trunk and branch blocks. */
    private static BlockState connectWall(BlockState state, BlockPos pos, Set<BlockPos> all) {
        if (!state.hasProperty(BlockStateProperties.NORTH_WALL)) {
            return state;
        }

        boolean n = all.contains(pos.north());
        boolean e = all.contains(pos.east());
        boolean s = all.contains(pos.south());
        boolean w = all.contains(pos.west());
        boolean vertical = all.contains(pos.above()) || all.contains(pos.below());

        boolean straight = (n && s && !e && !w) || (e && w && !n && !s);
        boolean up = vertical || !straight;

        state = state.setValue(BlockStateProperties.NORTH_WALL, n ? WallSide.LOW : WallSide.NONE);
        state = state.setValue(BlockStateProperties.EAST_WALL, e ? WallSide.LOW : WallSide.NONE);
        state = state.setValue(BlockStateProperties.SOUTH_WALL, s ? WallSide.LOW : WallSide.NONE);
        state = state.setValue(BlockStateProperties.WEST_WALL, w ? WallSide.LOW : WallSide.NONE);
        state = state.setValue(BlockStateProperties.UP, up);
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return state;
    }
}
