package net.got.worldgen.biome.placers;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Broadleaf trunk placer. Grows a different tree every time, in the style of the two hand-built
 * reference trees (see {@link BroadleafTreeGenerator}): a plus-shaped root flare and thick trunk,
 * limbs that fork and curve upward, thin branches at the edges and airy leaf clusters. Size follows
 * the configured tree height.
 *
 * <ul>
 *   <li>solid cells (trunk, roots, thick limbs) use {@code wood_provider}, the all-bark wood block
 *       (falls back to the normal trunk provider when absent),</li>
 *   <li>thin limb cells use {@code branch_provider}
 *       (falls back to logs lying along the limb when absent),</li>
 *   <li>leaf blobs are handed to {@link BroadleafFoliagePlacer} as attachments.</li>
 * </ul>
 */
public class BroadleafTrunkPlacer extends TrunkPlacer {

    /** How far a ground-level root cell may reach down to meet sloping terrain. */
    private static final int MAX_ROOT_DROP = 4;

    public static final MapCodec<BroadleafTrunkPlacer> CODEC = RecordCodecBuilder.mapCodec(instance ->
            trunkPlacerParts(instance)
                    .and(BlockStateProvider.CODEC.optionalFieldOf("branch_provider")
                            .forGetter(p -> p.branchProvider))
                    .and(BlockStateProvider.CODEC.optionalFieldOf("wood_provider")
                            .forGetter(p -> p.woodProvider))
                    .apply(instance, BroadleafTrunkPlacer::new));

    private final Optional<BlockStateProvider> branchProvider;
    private final Optional<BlockStateProvider> woodProvider;

    public BroadleafTrunkPlacer(int baseHeight, int heightRandA, int heightRandB) {
        this(baseHeight, heightRandA, heightRandB, Optional.empty(), Optional.empty());
    }

    public BroadleafTrunkPlacer(int baseHeight, int heightRandA, int heightRandB,
                                Optional<BlockStateProvider> branchProvider) {
        this(baseHeight, heightRandA, heightRandB, branchProvider, Optional.empty());
    }

    public BroadleafTrunkPlacer(int baseHeight, int heightRandA, int heightRandB,
                                Optional<BlockStateProvider> branchProvider,
                                Optional<BlockStateProvider> woodProvider) {
        super(baseHeight, heightRandA, heightRandB);
        this.branchProvider = branchProvider;
        this.woodProvider = woodProvider;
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

        BroadleafTreeGenerator.Result tree = BroadleafTreeGenerator.generate(
                new BroadleafTreeGenerator.Rand() {
                    @Override
                    public int nextInt(int bound) {
                        return random.nextInt(bound);
                    }

                    @Override
                    public double nextDouble() {
                        return random.nextDouble();
                    }

                    @Override
                    public boolean nextBoolean() {
                        return random.nextBoolean();
                    }
                }, freeTreeHeight);

        // every wood / branch block of the tree, used to connect the wall-style branch blocks
        Set<BlockPos> solid = new HashSet<>();
        for (BroadleafTreeGenerator.Cell c : tree.wood) solid.add(startPos.offset(c.x(), c.y(), c.z()));
        for (BroadleafTreeGenerator.Cell c : tree.thin) solid.add(startPos.offset(c.x(), c.y(), c.z()));

        BlockStateProvider wood = woodProvider.orElse(config.trunkProvider);

        // ---- solid wood: trunk, root flare and the thick limbs ---------------------------------
        for (BroadleafTreeGenerator.Cell c : tree.wood) {
            BlockPos pos = startPos.offset(c.x(), c.y(), c.z());

            if (c.y() == 0) {
                // ground layer: let the roots reach down to the terrain on slopes
                int drop = 0;
                while (drop < MAX_ROOT_DROP && isFree(level, pos.below(drop + 1))) drop++;
                setDirtAt(level, placer, random, pos.below(drop + 1), config);
                for (int d = drop; d >= 1; d--) {
                    placeState(level, placer, pos.below(d), wood.getState(random, pos.below(d)));
                }
            }
            placeState(level, placer, pos, wood.getState(random, pos));
        }

        // ---- thin branches --------------------------------------------------------------------
        for (BroadleafTreeGenerator.Cell c : tree.thin) {
            BlockPos pos = startPos.offset(c.x(), c.y(), c.z());

            if (branchProvider.isPresent()) {
                placeState(level, placer, pos, connectWall(branchProvider.get().getState(random, pos), pos, solid));
            } else {
                BlockState log = config.trunkProvider.getState(random, pos);
                if (log.hasProperty(RotatedPillarBlock.AXIS)) {
                    log = log.setValue(RotatedPillarBlock.AXIS, axisAlong(pos, solid));
                }
                placeState(level, placer, pos, log);
            }
        }

        // ---- crown: one attachment per leaf blob ----------------------------------------------
        List<FoliagePlacer.FoliageAttachment> attachments = new ArrayList<>();
        for (BroadleafTreeGenerator.Puff p : tree.puffs) {
            attachments.add(new FoliagePlacer.FoliageAttachment(
                    startPos.offset(p.x(), p.y(), p.z()),
                    BroadleafFoliagePlacer.PUFF_BASE + p.radius(), false));
        }
        return attachments;
    }

    // ---------------------------------------------------------------------------------------

    private void placeState(LevelSimulatedReader level, BiConsumer<BlockPos, BlockState> placer,
                            BlockPos pos, BlockState state) {
        if (isFree(level, pos)) {
            placer.accept(pos.immutable(), state);
        }
    }

    /** Axis a fallback log should lie along, following the limb it belongs to. */
    private static net.minecraft.core.Direction.Axis axisAlong(BlockPos pos, Set<BlockPos> all) {
        boolean x = all.contains(pos.east()) || all.contains(pos.west());
        boolean z = all.contains(pos.north()) || all.contains(pos.south());
        boolean y = all.contains(pos.above()) || all.contains(pos.below());
        if (y && !x && !z) return net.minecraft.core.Direction.Axis.Y;
        if (x && !z) return net.minecraft.core.Direction.Axis.X;
        if (z && !x) return net.minecraft.core.Direction.Axis.Z;
        return net.minecraft.core.Direction.Axis.Y;
    }

    /**
     * Sets wall connection / post properties from the neighbouring wood and branch blocks. The final
     * shapes are recomputed by the tree feature's neighbour update after placement, this just makes
     * the blocks correct from the start.
     */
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
