package net.got.worldgen.biome.placers;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Gives small trees (shrubs) a few twigs: short chains of branch blocks that grow out of the base
 * of the shrub, through the leaves, and sometimes poke out past the leaf edge. The branch block
 * comes from {@code branch_provider}, so a shrub gets the branch type that matches its leaves
 * (oak shrub -> oak branches, spruce shrub -> spruce branches).
 */
public class ShrubBranchDecorator extends TreeDecorator {

    public static final MapCodec<ShrubBranchDecorator> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    BlockStateProvider.CODEC.fieldOf("branch_provider").forGetter(d -> d.branchProvider),
                    Codec.intRange(0, 8).optionalFieldOf("min_branches", 2).forGetter(d -> d.minBranches),
                    Codec.intRange(0, 8).optionalFieldOf("max_branches", 4).forGetter(d -> d.maxBranches),
                    Codec.intRange(1, 5).optionalFieldOf("max_length", 3).forGetter(d -> d.maxLength)
            ).apply(instance, ShrubBranchDecorator::new));

    private final BlockStateProvider branchProvider;
    private final int minBranches;
    private final int maxBranches;
    private final int maxLength;

    public ShrubBranchDecorator(BlockStateProvider branchProvider, int minBranches, int maxBranches, int maxLength) {
        this.branchProvider = branchProvider;
        this.minBranches = Math.min(minBranches, maxBranches);
        this.maxBranches = Math.max(minBranches, maxBranches);
        this.maxLength = maxLength;
    }

    @Override
    protected TreeDecoratorType<?> type() {
        return TreePlacers.GOT_SHRUB_BRANCH_DECORATOR.get();
    }

    @Override
    public void place(Context context) {
        List<BlockPos> logs = context.logs();
        if (logs.isEmpty()) {
            return;
        }

        RandomSource random = context.random();
        BlockPos base = logs.get(0);
        Set<BlockPos> logSet = new HashSet<>(logs);

        int branches = minBranches + random.nextInt(maxBranches - minBranches + 1);
        Set<BlockPos> twigs = new LinkedHashSet<>();

        for (int i = 0; i < branches; i++) {
            Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            int length = 1 + random.nextInt(maxLength);
            BlockPos cur = base;
            for (int step = 0; step < length; step++) {
                cur = cur.relative(dir);
                if (!canReplace(context, cur) || logSet.contains(cur)) {
                    break;
                }
                twigs.add(cur.immutable());
                // the tip sometimes curls upwards
                if (step == length - 1 && random.nextInt(3) == 0) {
                    BlockPos tip = cur.above();
                    if (canReplace(context, tip)) {
                        twigs.add(tip.immutable());
                    }
                }
            }
        }

        if (twigs.isEmpty()) {
            return;
        }

        Set<BlockPos> solid = new HashSet<>(twigs);
        solid.addAll(logSet);
        for (BlockPos pos : twigs) {
            context.setBlock(pos, connectWall(branchProvider.getState(random, pos), pos, solid));
        }
    }

    private static boolean canReplace(Context context, BlockPos pos) {
        return context.level().isStateAtPosition(pos, s -> s.isAir() || s.is(BlockTags.LEAVES));
    }

    /** Same wall-connection logic the broadleaf trunk placer uses for its thin limbs. */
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
