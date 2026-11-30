package net.got.worldgen.biome.placers;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.List;

/**
 * Places an exact, hand-authored block pattern (relative x/z offsets from the origin),
 * each block snapped to the local surface. Configured entirely from JSON.
 */
public class PatternBlockPatchFeature extends Feature<PatternBlockPatchFeature.Config> {

    public record Entry(int x, int z, BlockState state) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.INT.fieldOf("x").forGetter(Entry::x),
                Codec.INT.fieldOf("z").forGetter(Entry::z),
                BlockState.CODEC.fieldOf("state").forGetter(Entry::state)
        ).apply(inst, Entry::new));
    }

    public record Config(List<Entry> blocks, List<BlockState> targets, int surfaceRange)
            implements FeatureConfiguration {}

    public static final Codec<Config> CONFIG_CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Entry.CODEC.listOf().fieldOf("blocks").forGetter(Config::blocks),
            BlockState.CODEC.listOf().fieldOf("targets").forGetter(Config::targets),
            Codec.intRange(0, 16).optionalFieldOf("surface_range", 4).forGetter(Config::surfaceRange)
    ).apply(inst, Config::new));

    public PatternBlockPatchFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        Config cfg = ctx.config();
        boolean placed = false;

        for (Entry e : cfg.blocks()) {
            BlockPos surface = findSurface(level, origin.offset(e.x(), 0, e.z()), cfg.surfaceRange());
            if (surface == null) continue;
            if (!isTarget(level.getBlockState(surface), cfg)) continue;
            level.setBlock(surface, e.state(), Block.UPDATE_CLIENTS);
            placed = true;
        }
        return placed;
    }

    private static BlockPos findSurface(WorldGenLevel level, BlockPos pos, int range) {
        for (int dy = range; dy >= -range; dy--) {
            BlockPos c = pos.above(dy);
            if (level.getBlockState(c).isAir()) continue;
            if (!level.getBlockState(c.above()).isAir()) continue;
            return c;
        }
        return null;
    }

    private static boolean isTarget(BlockState state, Config cfg) {
        for (BlockState t : cfg.targets()) {
            if (state.is(t.getBlock())) return true;
        }
        return false;
    }
}
